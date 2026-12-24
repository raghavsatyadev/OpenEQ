package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16be
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16be
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** Tanchjim Rita over Bluetooth serial: twelve bands. */
class RitaSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override val sendsPreamp: Boolean
    get() = false

  /** Each band also has a type byte nobody has decoded; untouched bands keep theirs. */
  private var pulled: List<Pair<EqBand, Int>> = emptyList()

  override suspend fun pull(slot: Int?): DeviceEq {
    val stream = StreamBuffer()
    val reply =
      link.request(0, bytes(0xFF, 0xA1, 0x01, 0x0B, 0xAA), REPLY_MS) { chunk ->
        stream.append(chunk.data)
        var frame = nextFrame(stream)
        while (frame != null && (frame.size < REPLY_SIZE || frame.u8(3) != 0x0B)) frame = nextFrame(stream)
        frame
      } ?: throw NoReplyException("EQ bands")
    pulled = List(BAND_COUNT) {
      val at = 5 + it * 7
      val band =
        EqBand(
          type = FilterType.PK,
          gain = reply.i16be(at + 1) / 100.0,
          freq = reply.u16be(at + 3).toDouble(),
          q = reply.u16be(at + 5) / 100.0,
        )
      band to reply.u8(at)
    }
    return DeviceEq(pulled.map { it.first }, preamp = null)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    link.write(
      packet {
        u8(0xFF, 0xA1, 0x56, 0x2B, 0x0C)
        plan.bands.take(BAND_COUNT).forEachIndexed { index, band ->
          u8(pulled.getOrNull(index)?.takeIf { it.first == band }?.second ?: PEAKING)
          u16be((band.gain * 100).round())
          u16be(band.freq.round())
          u16be((band.q * 100).round().coerceAtLeast(1))
        }
        u8(0xAA)
      }
    )
    return PushResult()
  }

  private fun nextFrame(stream: StreamBuffer): ByteArray? {
    stream.alignTo(0xFF, 0xA2)
    if (stream.size < 3) return null
    val length = 3 + stream.peek().u8(2)
    return if (stream.size < length) null else stream.take(length)
  }

  private companion object {
    const val BAND_COUNT = 12
    const val REPLY_SIZE = 89
    const val PEAKING = 0x01
    const val REPLY_MS = 8_000L
  }
}
