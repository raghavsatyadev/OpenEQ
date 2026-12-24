package io.github.raghavsatyadev.openeq.device.transport

import android.content.Context
import android.hardware.usb.UsbDevice
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/** Desktop amps and DSP boards that show up as a USB serial port. */
class AndroidSerialTransport(context: Context) : DeviceTransport {
  private val usb = AndroidUsb(context.applicationContext)

  override val type = ConnectionType.USB_SERIAL

  @Volatile private var openLink: AndroidSerialLink? = null

  override val changes: Flow<Unit> =
    usb.attachments.map { gone ->
      openLink?.takeIf { it.deviceName == gone?.deviceName }?.markClosed()
    }

  override suspend fun status(): TransportStatus = usb.status

  override suspend fun scan(): List<DeviceDescriptor> =
    withContext(Dispatchers.IO) { usb.devices.mapNotNull(::describe) }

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
      val driver =
        UsbSerialProber.getDefaultProber().probeDevice(target) ?: CdcAcmSerialDriver(target)
      val port =
        driver.ports.firstOrNull()
          ?: run {
            connection.close()
            throw DeviceLinkException("${device.name} has no serial port")
          }
      try {
        port.open(connection)
        port.setParameters(
          model.config.baudRate ?: USB_BAUD,
          DATA_BITS,
          UsbSerialPort.STOPBITS_1,
          UsbSerialPort.PARITY_NONE,
        )
        // Not every bridge has control lines.
        runCatching {
          port.dtr = true
          port.rts = true
        }
        AndroidSerialLink(port, target.deviceName).also {
          openLink = it
          it.start()
        }
      } catch (e: Throwable) {
        runCatching { port.close() }
        runCatching { connection.close() }
        if (e is DeviceLinkException) throw e
        throw DeviceLinkException("${device.name} could not be opened", e)
      }
    }
  }

  private fun describe(device: UsbDevice): DeviceDescriptor? =
    describeUsbSerial(device.vendorId, device.productId, device.deviceName)

  private companion object {
    const val DATA_BITS = 8
  }
}

private class AndroidSerialLink(
  private val port: UsbSerialPort,
  val deviceName: String,
) : DeviceLink(), SerialInputOutputManager.Listener {
  private val io = SerialInputOutputManager(port, this)

  fun start() = io.start()

  override fun onNewData(data: ByteArray) = deliver(0, data)

  override fun onRunError(e: Exception) = markClosed()

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) = runInterruptible(Dispatchers.IO) {
    try {
      port.write(data, WRITE_TIMEOUT_MS)
    } catch (e: IOException) {
      throw DeviceLinkException("The device refused the data", e)
    }
  }

  override suspend fun close() {
    markClosed()
    withContext(NonCancellable + Dispatchers.IO) {
      io.stop()
      runCatching { port.close() }
    }
  }

  private companion object {
    const val WRITE_TIMEOUT_MS = 2_000
  }
}
