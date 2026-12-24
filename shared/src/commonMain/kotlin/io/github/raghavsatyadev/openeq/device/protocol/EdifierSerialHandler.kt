package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.formatCompact
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * Edifier W830NB over Bluetooth serial. Write only. How the headphones encode a frequency is not
 * known beyond the values in [FREQUENCIES], so each band moves to the nearest of them.
 */
class EdifierSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override val sendsPreamp: Boolean
    get() = false

  override suspend fun pull(slot: Int?): DeviceEq? = null

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val moved = mutableListOf<String>()
    plan.bands.take(BAND_IDS.size).forEachIndexed { index, band ->
      val (freq, code) = FREQUENCIES.minBy { abs(it.first - band.freq) }
      if (band.isAudible && abs(freq - band.freq) >= 1) {
        moved += "${formatCompact(band.freq)} Hz moved to $freq Hz, the nearest the device knows"
      }
      link.write(setBand(BAND_IDS[index], code, band))
      delay(GAP_MS)
    }
    return PushResult(warnings = moved)
  }

  private fun setBand(
    id: Int,
    freqCode: Int,
    band: EqBand,
  ): ByteArray {
    val body = packet {
      u8(0xAA, 0xEC, 0x44)
      u16be(6)
      u8(id, 0xA5)
      u16be(freqCode)
      u8((0xA9 + band.gain.coerceIn(-6.0, 6.0) * 4).round())
      u8((0x95 + band.q.coerceIn(0.5, 5.0) * 14).round())
    }
    return packet {
      raw(body)
      u8(body.indices.sumOf { body.u8(it) })
    }
  }

  private companion object {
    const val GAP_MS = 50L
    val BAND_IDS = listOf(0xA5, 0xA4, 0xA7, 0xA6)
    val FREQUENCIES =
      listOf(
        20 to 0xA5B1,
        50 to 0xA597,
        75 to 0xA5EE,
        76 to 0xA5E9,
        77 to 0xA5E8,
        100 to 0xA5C1,
        150 to 0xA533,
        175 to 0xA50A,
        200 to 0xA56D,
        400 to 0xA435,
        500 to 0xA451,
        1000 to 0xA64D,
        1500 to 0xA079,
        2000 to 0xA275,
        3000 to 0xAE1D,
        3078 to 0xA9A3,
        4000 to 0xAA05,
        5000 to 0xB62D,
        6000 to 0xB2D5,
        8000 to 0xBAE5,
        10000 to 0x82B5,
      )
  }
}
