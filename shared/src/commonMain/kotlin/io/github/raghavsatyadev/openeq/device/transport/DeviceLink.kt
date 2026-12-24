package io.github.raghavsatyadev.openeq.device.transport

import kotlin.concurrent.Volatile
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Something the device sent. [reportId] is 0 on links without HID reports. */
class Inbound(
  val reportId: Int,
  val data: ByteArray,
)

open class DeviceLinkException(
  message: String,
  cause: Throwable? = null,
) : Exception(message, cause)

/** The device was unplugged, switched off or dropped the connection. */
class LinkClosedException(cause: Throwable? = null) :
  DeviceLinkException("The device is no longer connected", cause)

/** The device did not answer in time. */
class NoReplyException(what: String) : DeviceLinkException("The device did not answer: $what")

/**
 * An open byte pipe to one device, the same for HID, serial and Bluetooth.
 *
 * HID follows the WebHID convention: the report id travels next to the data and is never part of
 * it, on writes and on reads. One coroutine uses a link at a time (the controller holds a lock),
 * so replies can queue in [inbox] without being stolen.
 */
abstract class DeviceLink {
  private val inbox = Channel<Inbound>(INBOX_SIZE, BufferOverflow.DROP_OLDEST)

  /** Keeps a heartbeat from cutting into another write. */
  private val wire = Mutex()

  /** Sees every packet both ways, for the diagnostics log. */
  var trace: ((outgoing: Boolean, reportId: Int, data: ByteArray) -> Unit)? = null

  /** Called once when the other side goes away. */
  var onClosed: (() -> Unit)? = null

  /** Takes every packet instead of the inbox; null means the connection ended. */
  internal var tap: ((Inbound?) -> Unit)? = null

  val isClosed: Boolean
    get() = closed

  @Volatile private var closed = false

  /** Output reports the device declares, with their data length. Empty when unknown. */
  open val outputReports: Map<Int, Int>
    get() = emptyMap()

  protected abstract suspend fun send(
    reportId: Int,
    data: ByteArray,
  )

  protected open suspend fun sendFeature(
    reportId: Int,
    data: ByteArray,
  ): Unit = throw DeviceLinkException("This connection has no feature reports")

  /** One feature report without its id, or null when the device refuses. */
  protected open suspend fun fetchFeature(reportId: Int): ByteArray? = null

  /** False for commands this link cannot pass on, so nobody waits for their reply. */
  protected open fun carries(data: ByteArray): Boolean = true

  abstract suspend fun close()

  suspend fun write(
    reportId: Int,
    data: ByteArray,
  ) {
    if (closed) throw LinkClosedException()
    trace?.invoke(true, reportId, data)
    wire.withLock { send(reportId, data) }
  }

  suspend fun write(data: ByteArray) = write(0, data)

  suspend fun writeFeature(
    reportId: Int,
    data: ByteArray,
  ) {
    if (closed) throw LinkClosedException()
    trace?.invoke(true, reportId, data)
    wire.withLock { sendFeature(reportId, data) }
  }

  suspend fun readFeature(reportId: Int): ByteArray? {
    if (closed) throw LinkClosedException()
    val data = wire.withLock { fetchFeature(reportId) }
    if (data != null) trace?.invoke(false, reportId, data)
    return data
  }

  /** Forgets everything received so far, so the next reply belongs to the next request. */
  fun drain() {
    while (inbox.tryReceive().isSuccess) Unit
  }

  /** The first packet [parse] turns into a value, or null after [timeoutMs]. */
  suspend fun <T : Any> receive(
    timeoutMs: Long,
    parse: (Inbound) -> T?,
  ): T? =
    try {
      withTimeoutOrNull(timeoutMs) {
        var result: T? = null
        while (result == null) result = parse(inbox.receive())
        result
      }
    } catch (e: ClosedReceiveChannelException) {
      throw LinkClosedException(e)
    }

  /** Sends one packet and waits for the reply [parse] accepts. */
  suspend fun <T : Any> request(
    reportId: Int,
    data: ByteArray,
    timeoutMs: Long,
    parse: (Inbound) -> T?,
  ): T? {
    if (!carries(data)) return null
    drain()
    write(reportId, data)
    return receive(timeoutMs, parse)
  }

  /** Transports call this for every packet that arrives. */
  fun deliver(
    reportId: Int,
    data: ByteArray,
  ) {
    trace?.invoke(false, reportId, data)
    val packet = Inbound(reportId, data)
    tap?.invoke(packet) ?: inbox.trySend(packet)
  }

  /** Transports call this when the connection is gone; safe to call again. */
  fun markClosed() {
    if (closed) return
    closed = true
    inbox.close()
    tap?.invoke(null)
    onClosed?.invoke()
  }

  private companion object {
    const val INBOX_SIZE = 512
  }
}

/** Collects a reply that arrives in pieces, as serial and Bluetooth links deliver it. */
class StreamBuffer {
  private var data = ByteArray(0)

  val size: Int
    get() = data.size

  fun append(more: ByteArray): StreamBuffer = apply { data += more }

  fun peek(): ByteArray = data

  fun skip(count: Int) {
    data = data.copyOfRange(minOf(count, data.size), data.size)
  }

  /** Cuts off the first [count] bytes. */
  fun take(count: Int): ByteArray {
    val head = data.copyOf(minOf(count, data.size))
    skip(count)
    return head
  }

  /** Drops bytes until the buffer starts with [header] (or could still become it). */
  fun alignTo(vararg header: Int) {
    var start = 0
    while (start < data.size) {
      val rest = minOf(header.size, data.size - start)
      if ((0 until rest).all { data.u8(start + it) == header[it] }) break
      start++
    }
    skip(start)
  }
}
