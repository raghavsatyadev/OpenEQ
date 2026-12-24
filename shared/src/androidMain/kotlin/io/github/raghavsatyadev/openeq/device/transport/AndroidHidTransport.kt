package io.github.raghavsatyadev.openeq.device.transport

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbInterface
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.DeviceCatalog
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** USB DACs over Android's USB host API. */
class AndroidHidTransport(context: Context) : DeviceTransport {
  private val usb = AndroidUsb(context.applicationContext)

  override val type = ConnectionType.USB_HID

  @Volatile private var openLink: AndroidHidLink? = null

  override val changes: Flow<Unit> =
    usb.attachments.map { gone ->
      openLink?.takeIf { it.deviceName == gone?.deviceName }?.markClosed()
    }

  override suspend fun status(): TransportStatus = usb.status

  override suspend fun scan(): List<DeviceDescriptor> =
    withContext(Dispatchers.IO) {
      usb.devices.filter { it.hidInterfaces.isNotEmpty() }.mapNotNull(::describe)
    }

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink {
    val target =
      usb.devices.firstOrNull { it.deviceName == device.address }
        ?: usb.devices.firstOrNull { describe(it)?.key == device.key }
        ?: throw DeviceLinkException("${device.name} is not plugged in")
    usb.requirePermission(target)
    return withContext(Dispatchers.IO) {
      val connection =
        usb.manager?.openDevice(target)
          ?: throw DeviceLinkException("Android could not open ${device.name}")
      try {
        claim(connection, target, model.hidReportIds()).also { openLink = it }
      } catch (e: Exception) {
        connection.close()
        throw e
      }
    }
  }

  /** The key leaves the serial number out: Android hides it until USB access is granted. */
  private fun describe(device: UsbDevice): DeviceDescriptor? {
    val product = device.productName.orEmpty()
    val model =
      DeviceCatalog.resolveHid(device.vendorId, device.productId, product) ?: return null
    return DeviceDescriptor(
      key = hidKey(device.vendorId, device.productId, product.trim(), null),
      name = model.name,
      manufacturer = model.manufacturer,
      connection = type,
      vendorId = device.vendorId,
      productId = device.productId,
      address = device.deviceName,
      handler = model.handler,
      experimental = model.config.experimental == true,
    )
  }

  /**
   * Claims the HID interface that carries the EQ reports. Audio interfaces stay with Android, so
   * music keeps playing.
   */
  private fun claim(
    connection: UsbDeviceConnection,
    device: UsbDevice,
    wanted: List<Int>,
  ): AndroidHidLink {
    val options = device.hidInterfaces
    var best: Pair<UsbInterface, HidReportLayout?>? = null
    var bestScore = -1
    for (option in options) {
      // Try non-forcing claim first so media-key interfaces are not transiently detached unnecessarily.
      if (!connection.claimInterface(option, false) && !connection.claimInterface(option, true)) continue
      val layout = readLayout(connection, option)
      val score = score(layout, wanted)
      if (score > bestScore) {
        best?.let { connection.releaseInterface(it.first) }
        best = option to layout
        bestScore = score
      } else {
        connection.releaseInterface(option)
      }
    }
    val (hid, layout) =
      best ?: throw DeviceLinkException("Another app is using this device")
    return AndroidHidLink(connection, device.deviceName, hid, layout, wanted).also { it.start() }
  }

  private fun readLayout(
    connection: UsbDeviceConnection,
    hid: UsbInterface,
  ): HidReportLayout? {
    val buffer = ByteArray(DESCRIPTOR_SIZE)
    val size =
      connection.controlTransfer(
        UsbConstants.USB_DIR_IN or RECIPIENT_INTERFACE,
        GET_DESCRIPTOR,
        REPORT_DESCRIPTOR,
        hid.id,
        buffer,
        buffer.size,
        CONTROL_TIMEOUT_MS,
      )
    return if (size > 0) HidReportLayout.parse(buffer.copyOf(size)) else null
  }

  private fun score(
    layout: HidReportLayout?,
    wanted: List<Int>,
  ): Int {
    if (layout == null) return 0
    val ids = layout.outputs.keys + layout.features.keys
    val first = if (wanted.first() in ids) 4 else 0
    val any = if (wanted.any { it in ids }) 2 else 0
    return first + any + if (layout.hasVendorPage) 1 else 0
  }

  private val UsbDevice.hidInterfaces: List<UsbInterface>
    get() =
      (0 until interfaceCount).map(::getInterface).filter {
        it.interfaceClass == UsbConstants.USB_CLASS_HID && it.alternateSetting == 0
      }

  private companion object {
    const val RECIPIENT_INTERFACE = 0x01
    const val GET_DESCRIPTOR = 0x06
    const val REPORT_DESCRIPTOR = 0x2200
    const val DESCRIPTOR_SIZE = 4_096
    const val CONTROL_TIMEOUT_MS = 1_000
  }
}
