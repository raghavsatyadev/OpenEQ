package io.github.raghavsatyadev.openeq.device.transport

import com.fazecast.jSerialComm.SerialPort
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.catalog.SPP_SERVICE
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/**
 * Serial ports: USB bridges, or the ports the system makes for paired Bluetooth headphones,
 * depending on [type].
 */
class DesktopSerialTransport(override val type: ConnectionType) : DeviceTransport {
  init {
    require(type == ConnectionType.USB_SERIAL || type == ConnectionType.BLUETOOTH_SPP)
  }

  private val bluetooth = type == ConnectionType.BLUETOOTH_SPP

  override suspend fun status(): TransportStatus =
    withContext(Dispatchers.IO) {
      try {
        SerialPort.getCommPorts()
        TransportStatus.Ready
      } catch (_: LinkageError) {
        TransportStatus.Unavailable("Serial ports are not available on this computer")
      }
    }

  override suspend fun scan(): List<DeviceDescriptor> =
    withContext(Dispatchers.IO) {
      ports().mapNotNull { port ->
        val address = port.systemPortPath
        when {
          !bluetooth -> describeUsbSerial(port.vendorID, port.productID, address)
          port.isBluetooth() ->
            // Windows and macOS only make ports for the standard serial service.
            describeBluetoothSerial(port.descriptivePortName, address, setOf(SPP_SERVICE))
          else -> null
        }
      }
    }

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink =
    withContext(Dispatchers.IO) {
      val port =
        ports().firstOrNull { it.systemPortPath == device.address }
          ?: throw DeviceLinkException("${device.name} is not connected")
      val baud = model.config.baudRate ?: if (bluetooth) BLUETOOTH_BAUD else USB_BAUD
      port.setComPortParameters(baud, DATA_BITS, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY)
      port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, READ_TIMEOUT_MS, 0)
      if (!port.openPort()) {
        throw DeviceLinkException("${device.name} could not be opened. Another app may be using it")
      }
      port.setDTR()
      port.setRTS()
      DesktopSerialLink(port).also { it.start() }
    }

  private fun ports(): List<SerialPort> = SerialPort.getCommPorts().toList()

  private fun SerialPort.isBluetooth(): Boolean {
    val text = "$descriptivePortName $portDescription $systemPortName".lowercase()
    if ("incoming" in text) return false
    if ("bluetooth" in text || "rfcomm" in text) return true
    // macOS names the port after the headphones and gives it no USB ids.
    val mac = System.getProperty("os.name").startsWith("Mac")
    return mac && systemPortName.startsWith("cu.") && vendorID <= 0 && "debug" !in text
  }

  private companion object {
    const val DATA_BITS = 8
    const val READ_TIMEOUT_MS = 200
  }
}

private class DesktopSerialLink(private val port: SerialPort) : DeviceLink() {
  @Volatile private var running = true

  private val reader = Thread(::readLoop, "openeq-serial").apply { isDaemon = true }

  fun start() = reader.start()

  private fun readLoop() {
    val buffer = ByteArray(READ_SIZE)
    while (running) {
      val count = port.readBytes(buffer, buffer.size)
      if (count > 0) {
        deliver(0, buffer.copyOf(count))
      } else if (count < 0 || !port.isOpen) {
        running = false
        markClosed()
      }
    }
  }

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) = runInterruptible(Dispatchers.IO) {
    var offset = 0
    while (offset < data.size) {
      val sent = port.writeBytes(data, data.size - offset, offset)
      if (sent <= 0) throw LinkClosedException()
      offset += sent
    }
  }

  override suspend fun close() {
    markClosed()
    running = false
    withContext(NonCancellable + Dispatchers.IO) {
      port.closePort()
      reader.join(TimeUnit.SECONDS.toMillis(1))
    }
  }

  private companion object {
    const val READ_SIZE = 1_024
  }
}
