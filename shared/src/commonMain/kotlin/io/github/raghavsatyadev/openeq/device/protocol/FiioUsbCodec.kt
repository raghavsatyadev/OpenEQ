package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16be
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.startsWith
import io.github.raghavsatyadev.openeq.device.transport.u16be
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** The AA0A/BB0B packets FiiO uses over USB, both as HID reports and as a serial stream. */
internal object FiioUsbCodec {
  const val BAND = 0x15
  const val PRESET = 0x16
  const val GAIN = 0x17
  const val COUNT = 0x18
  const val SAVE = 0x19
  const val EQ_SWITCH = 0x1A

  private const val DATA_AT = 6
  private const val END = 0xEE

  fun get(
    command: Int,
    vararg data: Int,
  ): ByteArray = frame(0xBB, 0x0B, command, data)

  fun set(
    command: Int,
    vararg data: Int,
  ): ByteArray = frame(0xAA, 0x0A, command, data)

  private fun frame(
    first: Int,
    second: Int,
    command: Int,
    data: IntArray,
  ): ByteArray = bytes(first, second, 0, 0, command, data.size, *data, 0, END)

  fun setGain(db: Double): ByteArray {
    val raw = (db * 10).round()
    return set(GAIN, raw shr 8 and 0xFF, raw and 0xFF)
  }

  fun setBand(
    index: Int,
    band: EqBand,
  ): ByteArray {
    val data = packet {
      u8(index)
      u16be((band.gain * 10).round())
      u16be(band.freq.round())
      u16be((band.q * 100).round())
      u8(
        when (band.type) {
          FilterType.LSQ -> 1
          FilterType.HSQ -> 2
          else -> 0
        }
      )
    }
    return set(BAND, *IntArray(data.size) { data.u8(it) })
  }

  /** True for a reply to [command]; replies to a read carry the read header. */
  fun answers(
    reply: ByteArray,
    command: Int,
  ): Boolean = reply.startsWith(0xBB, 0x0B) && reply.u8(4) == command

  fun value(reply: ByteArray): Int = reply.u8(DATA_AT)

  fun gain(reply: ByteArray): Double = reply.i16be(DATA_AT) / 10.0

  fun bandIndex(reply: ByteArray): Int = reply.u8(DATA_AT)

  fun band(reply: ByteArray): EqBand {
    val freq = reply.u16be(DATA_AT + 3)
    val q = reply.u16be(DATA_AT + 5) / 100.0
    return EqBand(
      type =
        when (reply.u8(DATA_AT + 7)) {
          1 -> FilterType.LSQ
          2 -> FilterType.HSQ
          else -> FilterType.PK
        },
      freq = freq.toDouble(),
      gain = reply.i16be(DATA_AT + 1) / 10.0,
      q = if (q == 0.0) 1.0 else q,
      enabled = freq > 0,
    )
  }

  /** The next whole frame of a serial stream, or null until more bytes arrive. */
  fun nextFrame(stream: StreamBuffer): ByteArray? {
    while (stream.size > 0) {
      val data = stream.peek()
      val known = data.startsWith(0xBB, 0x0B) || data.startsWith(0xAA, 0x0A)
      if (!known && data.size >= 2) {
        stream.skip(1)
        continue
      }
      val length = DATA_AT + data.u8(DATA_AT - 1) + 2
      if (data.size < DATA_AT || data.size < length) return null
      if (data.u8(length - 1) == END) return stream.take(length)
      stream.skip(1)
    }
    return null
  }
}
