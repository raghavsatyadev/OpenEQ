package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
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
import io.github.raghavsatyadev.openeq.dsp.roundTo

/** Moondrop Edge over Bluetooth serial: five peaking bands, each gain stored one band later. */
class MoondropEdgeSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  override val sendsPreamp: Boolean
    get() = false

  override suspend fun pull(slot: Int?): DeviceEq {
    val stream = StreamBuffer()
    val reply =
      link.request(0, frame(QUERY, bytes(0x00, 0x04)), REPLY_MS) { chunk ->
        stream.append(chunk.data)
        var frame = nextFrame(stream)
        while (frame != null && (frame.u8(6) != FROM_DEVICE || frame.u8(7) != QUERY)) {
          frame = nextFrame(stream)
        }
        frame
      } ?: throw NoReplyException("EQ bands")
    if (reply.size < BANDS_AT + LAST_GAIN_AT + 2) {
      throw DeviceLinkException("The EQ reply is incomplete")
    }
    val bands = List(BAND_COUNT) {
      val at = BANDS_AT + it * BAND_SIZE
      val gainAt = if (it == BAND_COUNT - 1) BANDS_AT + LAST_GAIN_AT else at + BAND_SIZE
      EqBand(
        type = FilterType.PK,
        freq = reply.u16be(at + 2).toDouble(),
        gain = roundTo(reply.i16be(gainAt) / 60.0, 2),
        q = roundTo(reply.u16be(at + 4) / 4096.0, 3),
      )
    }
    return DeviceEq(bands, preamp = null)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val payload = packet {
      u8(0x00, 0x04)
      var previousGain = 0.0
      val padded = plan.bands.take(BAND_COUNT) + List((BAND_COUNT - plan.bands.size).coerceAtLeast(0)) { EqBand.Reset }
      padded.forEachIndexed { index, band ->
        u16be((previousGain * 60).round())
        u16be(band.freq.round())
        u16be((band.q * 4096).round().coerceIn(1, 0xFFFF))
        if (index < BAND_COUNT - 1) u8(0x00)
        previousGain = band.gain
      }
      u16be((previousGain * 60).round())
      u8(0x00)
    }
    link.write(frame(SET, payload))
    return PushResult()
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    link.write(frame(ENABLE, bytes(if (change.enabled) 1 else 0)))
  }

  private fun frame(
    command: Int,
    payload: ByteArray,
  ): ByteArray = packet {
    u8(0xFF, 0x04)
    u16be(payload.size)
    u8(0x00, 0x1D, 0x0A, command)
    raw(payload)
  }

  private fun nextFrame(stream: StreamBuffer): ByteArray? {
    stream.alignTo(0xFF, 0x04)
    if (stream.size < HEADER) return null
    val length = HEADER + stream.peek().u16be(2)
    return if (stream.size < length) null else stream.take(length)
  }

  private companion object {
    const val ENABLE = 0x03
    const val QUERY = 0x05
    const val SET = 0x06
    const val FROM_DEVICE = 0x0B
    const val HEADER = 8
    const val BANDS_AT = HEADER + 2
    const val BAND_SIZE = 7
    const val BAND_COUNT = 5
    const val LAST_GAIN_AT = 34
    const val REPLY_MS = 5_000L
  }
}
