package io.github.raghavsatyadev.openeq.device.transport

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbRequest
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/** One claimed HID interface: interrupt transfers in, interrupt or control transfers out. */
internal class AndroidHidLink(
  private val connection: UsbDeviceConnection,
  val deviceName: String,
  private val hid: UsbInterface,
  private val layout: HidReportLayout?,
  wanted: List<Int>,
) : DeviceLink() {
  private val numbered = layout?.numbered ?: wanted.any { it != 0 }

  private val endpoints = (0 until hid.endpointCount).map(hid::getEndpoint)
  private val input = endpoints.firstOrNull { it.direction == UsbConstants.USB_DIR_IN }
  private val output = endpoints.firstOrNull { it.direction == UsbConstants.USB_DIR_OUT }

  @Volatile private var running = true

  private val reader =
    input?.let { Thread({ readLoop(it) }, "openeq-usb").apply { isDaemon = true } }

  override val outputReports: Map<Int, Int>
    get() = layout?.outputs.orEmpty()

  fun start() {
    reader?.start()
  }

  private fun readLoop(endpoint: UsbEndpoint) {
    val request = UsbRequest()
    try {
      if (!request.initialize(connection, endpoint)) return
      val longest = layout?.inputs?.values?.maxOrNull() ?: 0
      val buffer = ByteBuffer.allocate(maxOf(endpoint.maxPacketSize, longest + 1))
      while (running) {
        buffer.clear()
        if (!request.queue(buffer)) break
        if (!await(request)) break
        val count = buffer.position()
        if (count == 0) continue
        val data = buffer.array()
        if (numbered) deliver(data.u8(0), data.copyOfRange(1, count))
        else deliver(0, data.copyOf(count))
      }
    } finally {
      request.cancel()
      request.close()
      running = false
      markClosed()
    }
  }

  /** The request stays queued across timeouts, so no packet is lost between two waits. */
  private fun await(request: UsbRequest): Boolean {
    while (running) {
      try {
        return connection.requestWait(READ_TIMEOUT_MS) === request
      } catch (_: TimeoutException) {
        continue
      }
    }
    return false
  }

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) = io {
    val report = frame(reportId, data, layout?.outputs)
    val sent =
      if (output != null) {
        connection.bulkTransfer(output, report, report.size, WRITE_TIMEOUT_MS)
      } else {
        control(SET_REPORT, OUTPUT_REPORT, reportId, report)
      }
    if (sent < report.size) throw DeviceLinkException("The device refused or truncated the data")
  }

  override suspend fun sendFeature(
    reportId: Int,
    data: ByteArray,
  ) = io {
    val report = frame(reportId, data, layout?.features)
    val sent = control(SET_REPORT, FEATURE_REPORT, reportId, report)
    if (sent < report.size) throw DeviceLinkException("The device refused or truncated the feature report")
  }

  override suspend fun fetchFeature(reportId: Int): ByteArray? = io {
    val prefix = if (numbered) 1 else 0
    val buffer = ByteArray((layout?.features?.get(reportId) ?: FEATURE_SIZE) + prefix)
    val count = control(GET_REPORT, FEATURE_REPORT, reportId, buffer)
    if (count > prefix) buffer.copyOfRange(prefix, count) else null
  }

  /** On the wire the report id comes first, but only when the device numbers its reports. */
  private fun frame(
    reportId: Int,
    data: ByteArray,
    lengths: Map<Int, Int>?,
  ): ByteArray {
    val body = data.copyOf(maxOf(data.size, lengths?.get(reportId) ?: 0))
    return if (numbered || reportId != 0) byteArrayOf(reportId.toByte()) + body else body
  }

  private fun control(
    request: Int,
    reportType: Int,
    reportId: Int,
    buffer: ByteArray,
  ): Int {
    val direction = if (request == GET_REPORT) UsbConstants.USB_DIR_IN else UsbConstants.USB_DIR_OUT
    return connection.controlTransfer(
      direction or UsbConstants.USB_TYPE_CLASS or RECIPIENT_INTERFACE,
      request,
      (reportType shl 8) or reportId,
      hid.id,
      buffer,
      buffer.size,
      WRITE_TIMEOUT_MS,
    )
  }

  override suspend fun close() {
    markClosed()
    running = false
    withContext(NonCancellable + Dispatchers.IO) {
      reader?.join(TimeUnit.SECONDS.toMillis(2))
      connection.releaseInterface(hid)
      connection.close()
    }
  }

  private suspend fun <T> io(block: () -> T): T =
    runInterruptible(Dispatchers.IO) {
      if (isClosed) throw LinkClosedException()
      block()
    }

  private companion object {
    const val RECIPIENT_INTERFACE = 0x01
    const val GET_REPORT = 0x01
    const val SET_REPORT = 0x09
    const val OUTPUT_REPORT = 0x02
    const val FEATURE_REPORT = 0x03
    const val FEATURE_SIZE = 64
    const val READ_TIMEOUT_MS = 250L
    const val WRITE_TIMEOUT_MS = 1_000
  }
}
