package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlinx.coroutines.delay

/** Conexant DSP cables. They take finished biquads for four sample rates and cannot be read. */
class ConexantHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override val sendsPreamp: Boolean = false

  override suspend fun activeSlot() = ActiveSlot(0)

  override suspend fun pull(slot: Int?): DeviceEq? = null

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val bands = plan.bands.take(BANDS)
    bands.forEachIndexed { index, band ->
      val number = index + 1
      val type =
        when (band.type) {
          FilterType.LSQ -> 1
          FilterType.HSQ -> 2
          else -> 0
        }
      send(SAVE, 0, number, band.freq.toInt(), (band.q * 256).round(), type, (band.gain * 256).round())
      RATES.forEach { (id, rate) ->
        send(SAVE, id, number, BIQUAD, *CoefficientEncoder.encode(band, rate))
      }
    }
    send(MODE, MODE, 0)
    return PushResult(warnings = overflowWarning(bands, RATES.last().second))
  }

  private suspend fun send(
    id: Int,
    vararg data: Int,
  ) {
    link.write(
      REPORT,
      packet {
          u8(1, 1, 0)
          i32le(data.size or (id shl 16))
          i32le(MAGIC)
          data.forEach { i32le(it) }
        }
        .copyOf(PACKET_SIZE),
    )
    delay(15)
  }

  private companion object {
    const val REPORT = 1
    const val PACKET_SIZE = 61
    const val MAGIC = 0xB307B0
    const val SAVE = 220
    const val MODE = 90
    const val BIQUAD = 3
    const val BANDS = 9
    val RATES = listOf(4 to 44_100.0, 5 to 48_000.0, 6 to 96_000.0, 7 to 192_000.0)
  }
}
