package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.formatCompact

/**
 * An EQ made safe for one device: exactly as many bands as it has, every value inside its range.
 * [warnings] say what had to change, in words for the user.
 */
class EqPushPlan(
  val bands: List<EqBand>,
  val preamp: Double,
  val warnings: List<String> = emptyList(),
) {
  companion object {
    fun of(
      bands: List<EqBand>,
      preamp: Double,
      limits: DeviceConstraints,
    ): EqPushPlan {
      val warnings = mutableListOf<String>()
      val fitted = cut(bands, limits.maxFilters, warnings).map { fit(it, limits, warnings) }
      val padded = fitted + List(limits.maxFilters - fitted.size) { EqBand.Reset }
      return EqPushPlan(padded, fitPreamp(preamp, limits, warnings), warnings.distinct())
    }

    /** Keeps the first bands that are on; bands that are off only fill what is left. */
    private fun cut(
      bands: List<EqBand>,
      room: Int,
      warnings: MutableList<String>,
    ): List<EqBand> {
      if (bands.size <= room) return bands
      val audible = bands.withIndex().filter { it.value.isAudible }
      if (audible.size > room) {
        warnings +=
          "The device has $room bands, so ${audible.size - room} of ${audible.size} were left out"
      }
      val silent = bands.withIndex().filter { !it.value.isAudible }
      return (audible.take(room) + silent.take((room - audible.size).coerceAtLeast(0)))
        .sortedBy { it.index }
        .map { it.value }
    }

    private fun fit(
      band: EqBand,
      limits: DeviceConstraints,
      warnings: MutableList<String>,
    ): EqBand {
      if (!band.enabled) return band.sane().copy(gain = 0.0)
      if (band.type !in limits.types) {
        if (band.isAudible) {
          warnings += "${band.type.label} filters are not supported, so that band is flat"
        }
        return EqBand.Reset
      }
      if (!band.freq.isFinite() || band.freq !in 20.0..20_000.0) {
        warnings += "Skipped band with invalid frequency to protect the DAC"
        return EqBand.Reset
      }
      val sane = band.sane()
      val gain = if (band.type.usesGain) sane.gain.coerceIn(limits.minGain, limits.maxGain) else 0.0
      val q = sane.q.coerceIn(limits.minQ.coerceAtLeast(0.05), limits.maxQ)
      if (gain != sane.gain && band.type.usesGain) {
        warnings +=
          "Gain is limited to ${formatCompact(limits.minGain)}..${formatCompact(limits.maxGain)} dB"
      }
      if (q != sane.q) {
        warnings += "Q is limited to ${formatCompact(limits.minQ)}..${formatCompact(limits.maxQ)}"
      }
      val result = sane.copy(gain = gain, q = q)
      val unstable =
        doubleArrayOf(44_100.0, 48_000.0, 96_000.0).any { rate ->
          !io.github.raghavsatyadev.openeq.dsp.BiquadMath.coefficients(result, rate).isStable
        }
      if (unstable) {
        warnings += "Skipped unstable filter at ${formatCompact(result.freq)} Hz to protect the DAC"
        return EqBand.Reset
      }
      return result
    }

    private fun EqBand.sane(): EqBand =
      copy(
        type = if (enabled) type else FilterType.PK,
        freq = if (freq.isFinite() && freq in 20.0..20_000.0) freq else 100.0,
        gain = if (gain.isFinite()) gain else 0.0,
        q = if (q.isFinite() && q in 0.01..100.0) q else 1.0,
      )

    private fun fitPreamp(
      preamp: Double,
      limits: DeviceConstraints,
      warnings: MutableList<String>,
    ): Double {
      val wanted = if (preamp.isFinite()) preamp else 0.0
      if (limits.deviceHandlesPregain) {
        if (wanted != 0.0) warnings += "The device sets its own level, so the preamp is not sent"
        return 0.0
      }
      // A preamp above 0 dB could clip on every device, and hardware gain floors (e.g. -12 dB on FiiO HID)
      // bound how far preamp can actually attenuate.
      val floor = maxOf(-MAX_CUT, limits.minGain.coerceAtMost(0.0))
      val safe = wanted.coerceIn(floor, 0.0)
      if (safe != wanted) warnings += "The preamp is limited to ${formatCompact(floor)}..0 dB on this device"
      return safe
    }

    private const val MAX_CUT = 24.0
  }
}
