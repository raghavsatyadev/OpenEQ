package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.BAND
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.READ
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.REPORT
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.WRITE
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16le
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand

/** Moondrop's current USB firmware: Walkplay band packets with its own commit and preamp. */
class MoondropHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override suspend fun activeSlot(): ActiveSlot =
    ActiveSlot(ask(ACTIVE_EQ, bytes(READ, ACTIVE_EQ, 0)) { it.u8(3) })

  override suspend fun pull(slot: Int?): DeviceEq {
    val bands =
      List(bandCount) { index ->
        val raw =
          ask(BAND, bytes(READ, BAND, 0x18, 0, index, 0)) { WalkplayBands.read(it) }
            ?: throw NoReplyException("band ${index + 1} of $bandCount")
        if (raw.freq in 11 until 24_000 && raw.q > 0) {
          EqBand(raw.type, raw.freq.toDouble(), raw.gain, raw.q)
        } else EqBand.Reset.copy(enabled = false)
      }
    val preamp = ask(PRE_GAIN, bytes(READ, PRE_GAIN)) { it.i16le(3) / 256.0 } ?: 0.0
    return DeviceEq(bands, preamp)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    // Write negative preamp before applying boosts so hardware never briefly clips at 0 dB preamp.
    if (!model.constraints.deviceHandlesPregain && plan.preamp < 0.0) {
      val raw = (plan.preamp * 256).round()
      link.write(REPORT, bytes(WRITE, PRE_GAIN, 0, raw, raw shr 8))
    }
    plan.bands.forEachIndexed { index, band ->
      link.write(REPORT, WalkplayBands.write(index, band, CUSTOM_EQ).copyOf(PACKET_SIZE))
      link.write(REPORT, bytes(WRITE, APPLY_BAND, index, 0, 0xFF, 0xFF, 0xFF).copyOf(PACKET_SIZE))
    }
    if (!model.constraints.deviceHandlesPregain && plan.preamp >= 0.0) {
      val raw = (plan.preamp * 256).round()
      link.write(REPORT, bytes(WRITE, PRE_GAIN, 0, raw, raw shr 8))
    }
    link.write(REPORT, bytes(WRITE, SAVE))
    return PushResult(warnings = overflowWarning(plan.bands, WalkplayBands.SAMPLE_RATE))
  }

  override suspend fun selectSlot(slot: Int) =
    link.write(REPORT, bytes(WRITE, ACTIVE_EQ, slot))

  private suspend fun <T : Any> ask(
    command: Int,
    request: ByteArray,
    parse: (ByteArray) -> T?,
  ): T? =
    link.request(REPORT, request, 1_000) { reply ->
      reply.data.takeIf { it.u8(0) == READ && it.u8(1) == command }?.let(parse)
    }

  private companion object {
    const val SAVE = 0x01
    const val APPLY_BAND = 0x0A
    const val ACTIVE_EQ = 0x0F
    const val PRE_GAIN = 0x23
    const val CUSTOM_EQ = 7
    const val PACKET_SIZE = 63
  }
}
