package io.github.raghavsatyadev.openeq.device.transport

import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.DeviceCatalog
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.hid4java.HidDevice
import org.hid4java.HidManager
import org.hid4java.HidServices
import org.hid4java.HidServicesListener
import org.hid4java.HidServicesSpecification
import org.hid4java.ScanMode
import org.hid4java.event.HidServicesEvent

/** USB DACs through the operating system's HID driver (hidapi). */
class DesktopHidTransport : DeviceTransport {
  override val type = ConnectionType.USB_HID

  private val attachments =
    MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
  override val changes: Flow<Unit> = attachments

  @Volatile private var openLink: DesktopHidLink? = null

  /** Fails when the native library cannot load; the message is kept for [status]. */
  private val services: Result<HidServices> by lazy {
    try {
      val spec =
        HidServicesSpecification().apply {
          setAutoStart(false)
          setAutoShutdown(true)
          // hid4java's own reader would hand each packet to a listener without its real length.
          setAutoDataRead(false)
          setScanMode(ScanMode.SCAN_AT_FIXED_INTERVAL_WITH_PAUSE_AFTER_WRITE)
          setScanInterval(SCAN_INTERVAL_MS)
          setPauseInterval(PAUSE_AFTER_WRITE_MS)
        }
      val hid = HidManager.getHidServices(spec)
      hid.addHidServicesListener(Attachments())
      hid.start()
      Result.success(hid)
    } catch (e: Exception) {
      Result.failure(e)
    } catch (e: LinkageError) {
      Result.failure(e)
    }
  }

  override suspend fun status(): TransportStatus =
    withContext(Dispatchers.IO) {
      if (services.isSuccess) TransportStatus.Ready
      else TransportStatus.Unavailable("USB access is not available on this computer")
    }

  override suspend fun scan(): List<DeviceDescriptor> =
    withContext(Dispatchers.IO) {
      attached()
        .groupBy { hidKey(it.vid, it.pid, it.label, it.serialNumber) }
        .mapNotNull { (key, interfaces) -> describe(key, interfaces.first()) }
    }

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink =
    withContext(Dispatchers.IO) {
      val interfaces =
        attached().filter { hidKey(it.vid, it.pid, it.label, it.serialNumber) == device.key }
      if (interfaces.isEmpty()) throw DeviceLinkException("${device.name} is not plugged in")
      val wanted = model.hidReportIds()
      // Windows lists every HID collection on its own; the EQ sits in the vendor one.
      val ranked = interfaces.sortedByDescending { if (it.page >= HidReportLayout.VENDOR_PAGE) 1 else 0 }
      val opened = mutableListOf<Pair<HidDevice, HidReportLayout?>>()
      try {
        for (hid in ranked) {
          if (hid.open()) {
            try {
              opened += hid to layoutOf(hid)
            } catch (e: Throwable) {
              runCatching { hid.close() }
              throw e
            }
          }
        }
        if (opened.isEmpty()) throw DeviceLinkException(openHelp(device, interfaces.first()))
        val best = opened.maxBy { (hid, layout) -> score(hid, layout, wanted) }
        opened.forEach { (hid, _) -> if (hid !== best.first) runCatching { hid.close() } }
        DesktopHidLink(best.first, best.second, wanted).also {
          openLink = it
          it.start()
        }
      } catch (e: Throwable) {
        opened.forEach { (hid, _) -> runCatching { hid.close() } }
        throw e
      }
    }

  override fun close() {
    services.getOrNull()?.shutdown()
  }

  private fun attached(): List<HidDevice> =
    services
      .getOrElse { throw DeviceLinkException("USB access is not available on this computer", it) }
      .attachedHidDevices

  private fun describe(
    key: String,
    hid: HidDevice,
  ): DeviceDescriptor? {
    val model = DeviceCatalog.resolveHid(hid.vid, hid.pid, hid.label) ?: return null
    return DeviceDescriptor(
      key = key,
      name = model.name,
      manufacturer = model.manufacturer,
      connection = type,
      vendorId = hid.vid,
      productId = hid.pid,
      address = hid.path.orEmpty(),
      handler = model.handler,
      experimental = model.config.experimental == true,
    )
  }

  private fun layoutOf(hid: HidDevice): HidReportLayout? {
    val buffer = ByteArray(DESCRIPTOR_SIZE)
    val size = hid.getReportDescriptor(buffer)
    return if (size > 0) HidReportLayout.parse(buffer.copyOf(size)) else null
  }

  private fun score(
    hid: HidDevice,
    layout: HidReportLayout?,
    wanted: List<Int>,
  ): Int {
    val vendorPage = if (hid.page >= HidReportLayout.VENDOR_PAGE) 1 else 0
    if (layout == null) return vendorPage
    val ids = layout.outputs.keys + layout.features.keys
    val first = if (wanted.first() in ids) 4 else 0
    return vendorPage + first + (if (wanted.any { it in ids }) 2 else 0)
  }

  private fun openHelp(
    device: DeviceDescriptor,
    hid: HidDevice,
  ): String =
    if (System.getProperty("os.name").startsWith("Linux")) {
      "Linux does not allow access to ${device.name}. Add a udev rule for USB vendor " +
        "${hid.vid.toString(16).padStart(4, '0')} and plug it in again"
    } else {
      "${device.name} is in use by another app"
    }

  private inner class Attachments : HidServicesListener {
    override fun hidDeviceAttached(event: HidServicesEvent) {
      attachments.tryEmit(Unit)
    }

    override fun hidDeviceDetached(event: HidServicesEvent) {
      openLink?.takeIf { it.path == event.hidDevice?.path }?.markClosed()
      attachments.tryEmit(Unit)
    }

    override fun hidFailure(event: HidServicesEvent) = Unit

    override fun hidDataReceived(event: HidServicesEvent) = Unit
  }

  private companion object {
    const val SCAN_INTERVAL_MS = 2_000
    const val PAUSE_AFTER_WRITE_MS = 5_000
    const val DESCRIPTOR_SIZE = 4_096
  }
}

private val HidDevice.vid: Int
  get() = vendorId and 0xFFFF

private val HidDevice.pid: Int
  get() = productId and 0xFFFF

private val HidDevice.page: Int
  get() = usagePage and 0xFFFF

private val HidDevice.label: String
  get() = product.orEmpty().trim()

private class DesktopHidLink(
  private val hid: HidDevice,
  private val layout: HidReportLayout?,
  wanted: List<Int>,
) : DeviceLink() {
  val path: String? = hid.path

  /** Without a descriptor, a non-zero protocol report id means the reports are numbered. */
  private val numbered = layout?.numbered ?: wanted.any { it != 0 }

  @Volatile private var running = true
  @Volatile private var handleClosed = false
  private val hidLock = ReentrantReadWriteLock()

  private val reader =
    Thread(::readLoop, "openeq-hid").apply { isDaemon = true }

  override val outputReports: Map<Int, Int>
    get() = layout?.outputs.orEmpty()

  fun start() = reader.start()

  private fun closeHandleOnce() {
    hidLock.write {
      if (!handleClosed) {
        handleClosed = true
        runCatching { hid.close() }
      }
    }
  }

  private fun readLoop() {
    val buffer = ByteArray(READ_SIZE)
    while (running) {
      val count = hid.read(buffer, READ_TIMEOUT_MS)
      when {
        count > 0 && numbered -> deliver(buffer.u8(0), buffer.copyOfRange(1, count))
        count > 0 -> deliver(0, buffer.copyOf(count))
        count < 0 -> {
          running = false
          markClosed()
        }
      }
    }
    // Wait for any in-flight write/feature calls before freeing the native hidapi handle.
    closeHandleOnce()
  }

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) = io {
    val size = maxOf(data.size, layout?.outputs?.get(reportId) ?: 0)
    val sent = hid.write(data.copyOf(size), size, reportId.toByte())
    if (sent < size) throw DeviceLinkException("The device refused or truncated the data: ${hid.lastErrorMessage}")
  }

  override suspend fun sendFeature(
    reportId: Int,
    data: ByteArray,
  ) = io {
    val size = maxOf(data.size, layout?.features?.get(reportId) ?: 0)
    val sent = hid.sendFeatureReport(data.copyOf(size), reportId.toByte())
    if (sent < size) throw DeviceLinkException("The device refused or truncated the feature report: ${hid.lastErrorMessage}")
  }

  override suspend fun fetchFeature(reportId: Int): ByteArray? = io {
    val buffer = ByteArray(maxOf(layout?.features?.get(reportId) ?: FEATURE_SIZE, 1))
    // The count includes the report id, which hid4java already took out of the buffer.
    val count = hid.getFeatureReport(buffer, reportId.toByte()) - 1
    if (count > 0) buffer.copyOf(minOf(count, buffer.size)) else null
  }

  override suspend fun close() {
    markClosed()
    running = false
    withContext(Dispatchers.IO) {
      reader.join(TimeUnit.SECONDS.toMillis(2))
      if (!reader.isAlive) {
        closeHandleOnce()
      }
    }
  }

  private suspend fun <T> io(block: () -> T): T =
    runInterruptible(Dispatchers.IO) {
      hidLock.read {
        if (!running || handleClosed) throw LinkClosedException()
        block()
      }
    }

  private companion object {
    const val READ_SIZE = 1_025
    const val READ_TIMEOUT_MS = 200
    const val FEATURE_SIZE = 64
  }
}
