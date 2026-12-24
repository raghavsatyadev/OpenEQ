package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8

/** The USB ids a WalkPlay chip reports over Bluetooth. */
internal class ChipId(
  val vendorId: Int,
  val productId: Int,
)

/**
 * Lets [WalkplayHidHandler] run over Bluetooth LE by translating its HID reports to WalkPlay's
 * BLE frames (`4B direction command length payload`) and back. Commands without a BLE twin, and
 * the ones that erase or reset the chip, are dropped.
 */
internal class WalkplayBleLink(private val ble: DeviceLink) : DeviceLink() {
  init {
    ble.tap = { packet ->
      if (packet == null) markClosed() else toHid(packet.data)?.let { deliver(REPORT, it) }
    }
  }

  override fun carries(data: ByteArray): Boolean = toBle(data) != null

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) {
    toBle(data)?.let { ble.write(it) }
  }

  override suspend fun close() = ble.close()

  /** Which chip this is, or null when it stays silent. */
  suspend fun chipId(): ChipId? {
    repeat(ID_ATTEMPTS) {
      drain()
      ble.write(frame(READ, CHIP_ID, 0, 0, 0, 0))
      val id =
        receive(ID_REPLY_MS) { packet ->
          packet.data
            .takeIf { it.u8(1) in CHIP_ID_REPLIES && it.u8(2) >= 6 }
            ?.let { ChipId(it.u16le(3), it.u16le(5)) }
        }
      if (id != null && (id.vendorId != 0 || id.productId != 0)) return id
    }
    return null
  }

  private fun toBle(hid: ByteArray): ByteArray? {
    val direction = hid.u8(0)
    val read = direction == READ
    return when (hid.u8(1)) {
      0x09 -> {
        val payload = IntArray(maxOf(BAND_PAYLOAD, hid.size - 3)) { hid.u8(3 + it) }
        frame(direction, 0x09, *payload)
      }
      // The first byte after the command is 0 when USB switches the EQ off; BLE cannot.
      0x01 -> if (read || hid.u8(2) == 0) null else frame(WRITE, 0x04, 0)
      0x02 -> frame(direction, 0x02, hid.level(read, 3), hid.level(read, 4))
      0x03 -> frame(direction, 0x03, hid.level(read, 3), hid.level(read, 4))
      0x0A -> if (read) null else frame(WRITE, 0x0A, 0)
      0x11 -> if (read) null else frame(WRITE, 0x11, (hid.u8(3) - 1).coerceAtLeast(0))
      0x19 -> if (read) null else frame(WRITE, 0x18, if (hid.u8(3) != 0) 2 else 0)
      // Noise reduction is stored the other way round.
      0x1B -> frame(direction, 0x31, if (read || hid.u8(3) != 0) 0 else 1)
      else -> null
    }
  }

  private fun ByteArray.level(
    read: Boolean,
    at: Int,
  ): Int = if (read) 0 else u8(at)

  private fun toHid(frame: ByteArray): ByteArray? {
    if (frame.u8(0) != REPORT) return null
    return when (frame.u8(2)) {
      0x31 -> bytes(frame.u8(1), 0x1B, 1, if (frame.u8(4) == 0) 1 else 0)
      0x02 -> bytes(frame.u8(1), 0x02, 2, frame.u8(4), frame.u8(5))
      else -> frame.copyOfRange(1, frame.size)
    }
  }

  private fun frame(
    direction: Int,
    command: Int,
    vararg payload: Int,
  ): ByteArray =
    bytes(REPORT, direction, command, payload.size + 2, *payload)
      .copyOf(maxOf(FRAME_SIZE, payload.size + 6))

  private companion object {
    const val REPORT = 0x4B
    const val READ = 0x80
    const val WRITE = 0x01
    const val CHIP_ID = 0x0E
    val CHIP_ID_REPLIES = listOf(0x27, 0x0E)
    const val FRAME_SIZE = 64
    const val BAND_PAYLOAD = 58
    const val ID_ATTEMPTS = 4
    const val ID_REPLY_MS = 1_500L
  }
}
