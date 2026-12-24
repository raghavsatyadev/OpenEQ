package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u8
import kotlinx.coroutines.delay

/** EarFun Tune Pro over Bluetooth serial. Write only, and every band has a fixed width. */
class EarfunSerialHandler(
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
    plan.bands.take(BAND_COUNT).forEachIndexed { index, band ->
      val payload = packet {
        u8(0x0A, index + 1, 0xFE, 0x20)
        u16be((band.freq * 3).round())
        u16be((band.gain * 100 / 3).round())
        u8(0x0B, 0x33)
      }
      // The first payload byte counts twice.
      val checksum = payload.u8(0) + payload.indices.sumOf { payload.u8(it) }
      link.write(
        packet {
          u8(0xEF, 0x20, 0x95, 0x0A)
          raw(payload)
          u8(checksum, 0xFE)
        }
      )
      delay(GAP_MS)
    }
    val warning = "The headphones use their own fixed Q, so the curve will differ a little"
    return PushResult(
      warnings = if (plan.bands.any { it.isAudible }) listOf(warning) else emptyList()
    )
  }

  private companion object {
    const val BAND_COUNT = 10
    const val GAP_MS = 50L
  }
}
