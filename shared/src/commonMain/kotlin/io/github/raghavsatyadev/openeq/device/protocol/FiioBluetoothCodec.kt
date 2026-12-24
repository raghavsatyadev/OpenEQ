package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16be
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16be
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

/**
 * FiiO's Bluetooth protocol, the same over SPP and BLE:
 * `F1 10 length(BE) group command payload FF`, where the length counts the whole packet.
 */
internal object FiioBluetoothCodec {
  const val BAND_COUNT = 10

  val VERSION = Command(0x00, 0x02)
  val BATTERY = Command(0x00, 0x03)
  val GET_ENABLED = Command(0x03, 0x01)
  val SET_ENABLED = Command(0x13, 0x01)
  val GET_BANDS = Command(0x03, 0x0D)
  val SET_BAND = Command(0x13, 0x0D)

  class Command(
    val group: Int,
    val id: Int,
  )

  fun frame(
    command: Command,
    payload: ByteArray,
  ): ByteArray = packet {
    u8(0xF1, 0x10)
    u16be(payload.size + OVERHEAD)
    u8(command.group, command.id)
    raw(payload)
    u8(0xFF)
  }

  fun readBands(): ByteArray = frame(GET_BANDS, bytes(1, 0, BAND_COUNT - 1))

  fun writeBand(
    index: Int,
    band: EqBand,
  ): ByteArray =
    frame(
      SET_BAND,
      packet {
        u8(1, index, index)
        u16be((band.gain * 10).round())
        u16be(band.freq.round())
        u16be((band.q * 100).round())
        u8(typeCode(band.type))
      },
    )

  fun bands(frame: ByteArray): List<EqBand>? {
    if (frame.size < BANDS_AT + BAND_COUNT * BAND_SIZE + 1) return null
    return List(BAND_COUNT) {
      val at = BANDS_AT + it * BAND_SIZE
      EqBand(
        type = type(frame.u8(at + 6)),
        freq = frame.u16be(at + 2).toDouble(),
        gain = frame.i16be(at) / 10.0,
        q = frame.u16be(at + 4) / 100.0,
      )
    }
  }

  /** The next whole frame, or null until more bytes arrive. */
  fun nextFrame(stream: StreamBuffer): ByteArray? {
    while (true) {
      stream.alignTo(0xF1, 0x10)
      if (stream.size < 4) return null
      val length = stream.peek().u16be(2)
      if (length !in OVERHEAD..MAX_FRAME) {
        stream.skip(1)
        continue
      }
      if (stream.size < length) return null
      if (stream.peek().u8(length - 1) == 0xFF) return stream.take(length)
      stream.skip(1)
    }
  }

  fun answers(
    frame: ByteArray,
    command: Command,
  ): Boolean = frame.u8(4) == command.group && frame.u8(5) == command.id

  private fun type(code: Int): FilterType =
    when (code) {
      1 -> FilterType.LSQ
      2 -> FilterType.HSQ
      else -> FilterType.PK
    }

  private fun typeCode(type: FilterType): Int =
    when (type) {
      FilterType.LSQ -> 1
      FilterType.HSQ -> 2
      else -> 0
    }

  private const val OVERHEAD = 7
  private const val MAX_FRAME = 1_024
  private const val BANDS_AT = 9
  private const val BAND_SIZE = 7
}
