package io.github.raghavsatyadev.openeq.dsp

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import kotlin.math.abs
import kotlin.math.max

/** Severity of an acoustic or hardware-safety check before applying/pushing an EQ. */
enum class SafetyLevel {
  /** Within normal listening & hardware headroom limits. */
  Safe,

  /** Noticeable boost or missing preamp — amber warning banner recommended. */
  Caution,

  /** Extreme gain, unstable filter, clipping risk, or experimental device — confirm before push. */
  Danger,
}

data class SafetyFinding(
  val level: SafetyLevel,
  val title: String,
  val detail: String,
  val canAutoFixPreamp: Boolean = false,
)

data class SafetyAssessment(
  val level: SafetyLevel,
  val peakFilterBoostDb: Double,
  val netPeakDb: Double,
  val recommendedPreampDb: Double,
  val findings: List<SafetyFinding>,
  /** True when a filter is non-finite or mathematically unstable and must never be pushed. */
  val hasHardBlock: Boolean = false,
) {
  val requiresConfirmation: Boolean
    get() = level == SafetyLevel.Danger

  val hasWarnings: Boolean
    get() = findings.isNotEmpty()
}

/**
 * Protects connected DACs, IEM drivers, and ears from clipping, unstable biquads, extreme boosts,
 * and unverified protocol writes.
 */
object SafetyGuard {
  private const val CAUTION_NET_PEAK_DB = 2.0
  private const val DANGER_NET_PEAK_DB = 6.0
  private const val CAUTION_BAND_BOOST_DB = 8.0
  private const val DANGER_BAND_BOOST_DB = 10.0
  private const val DANGER_BAND_CUT_DB = -15.0
  private const val SUB_BASS_HZ = 60.0
  private const val CAUTION_HIGH_Q = 8.0
  private const val DANGER_HIGH_Q = 12.0
  private const val HIGH_Q_MIN_GAIN_DB = 4.0
  private val CHECK_RATES = doubleArrayOf(44_100.0, 48_000.0, 96_000.0)

  fun evaluate(
    bands: List<EqBand>,
    preampDb: Double,
    autoPreampEnabled: Boolean = true,
    constraints: DeviceConstraints? = null,
    experimentalDevice: Boolean = false,
    sendsPreamp: Boolean = true,
  ): SafetyAssessment {
    val findings = mutableListOf<SafetyFinding>()
    var hardBlock = false

    // Evaluate both the log grid AND every active finite band center frequency so narrow high-Q spikes are never missed.
    val baseGrid = BiquadMath.logGrid(count = 200)
    val finiteBands =
      bands.filter {
        it.isAudible &&
          it.freq.isFinite() &&
          it.gain.isFinite() &&
          it.q.isFinite() &&
          it.freq in 20.0..20_000.0 &&
          it.q > 0.0
      }
    val bandCenters = finiteBands.map { it.freq }
    val grid = (baseGrid.toList() + bandCenters).distinct().sorted().toDoubleArray()
    val rawResponse = BiquadMath.response(finiteBands, grid, preamp = 0.0)
    val peakBoost = max(0.0, rawResponse.filter { it.isFinite() }.maxOrNull() ?: 0.0)

    if (!preampDb.isFinite()) {
      hardBlock = true
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Invalid preamp value",
          "Preamp is non-finite and must be reset before pushing or playing audio.",
          canAutoFixPreamp = sendsPreamp,
        )
    } else if (preampDb > 0.0) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Positive preamp (+${formatCompact(preampDb, 1)} dB) risks digital clipping",
          "Preamp should stay at or below 0 dB; positive preamp amplifies all frequencies past full scale.",
          canAutoFixPreamp = sendsPreamp,
        )
    }
    val effectivePreamp = if (sendsPreamp && preampDb.isFinite()) preampDb else 0.0
    val netPeak = peakBoost + effectivePreamp
    val recommendedPreamp = BiquadMath.autoPreamp(finiteBands)

    // 1. Biquad stability & finite check across common DAC sample rates (44.1 / 48 / 96 kHz).
    for (band in bands) {
      if (!band.enabled) continue
      if (
        !band.freq.isFinite() ||
          !band.gain.isFinite() ||
          !band.q.isFinite() ||
          band.freq !in 20.0..20_000.0 ||
          band.q <= 0.0
      ) {
        hardBlock = true
        findings +=
          SafetyFinding(
            SafetyLevel.Danger,
            "Invalid filter parameter",
            "A band contains an out-of-range or non-finite value and cannot be sent to hardware.",
          )
        continue
      }
      val unstable = CHECK_RATES.any { rate -> !BiquadMath.coefficients(band, rate).isStable }
      if (unstable) {
        hardBlock = true
        findings +=
          SafetyFinding(
            SafetyLevel.Danger,
            "Unstable filter at ${formatCompact(band.freq)} Hz",
            "Filter poles fall outside the unit circle at standard DAC sample rates and could cause loud oscillation.",
          )
      }
    }

    // 2. Net digital clipping / headroom check.
    if (netPeak > DANGER_NET_PEAK_DB) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Severe clipping & ear-safety risk (+${formatCompact(netPeak, 1)} dB net)",
          "Positive boost exceeds headroom by ${formatCompact(netPeak, 1)} dB. Digital clipping can distort harshly and stress IEM drivers.",
          canAutoFixPreamp = sendsPreamp,
        )
    } else if (netPeak > CAUTION_NET_PEAK_DB) {
      findings +=
        SafetyFinding(
          SafetyLevel.Caution,
          "Headroom warning (+${formatCompact(netPeak, 1)} dB net)",
          if (sendsPreamp) {
            "Set preamp to ${formatCompact(recommendedPreamp, 1)} dB to prevent digital clipping."
          } else {
            "This device does not support preamp attenuation; lower source volume or reduce boosts."
          },
          canAutoFixPreamp = sendsPreamp,
        )
    } else if (!autoPreampEnabled && netPeak > 0.2) {
      findings +=
        SafetyFinding(
          SafetyLevel.Caution,
          if (sendsPreamp) {
            "Auto-preamp is off (+${formatCompact(netPeak, 1)} dB over 0 dBFS)"
          } else {
            "Boost exceeds 0 dBFS (+${formatCompact(netPeak, 1)} dB) without hardware preamp"
          },
          if (sendsPreamp) {
            "Recommended preamp is ${formatCompact(recommendedPreamp, 1)} dB to prevent digital clipping."
          } else {
            "This device does not support preamp attenuation; lower source volume or reduce boosts."
          },
          canAutoFixPreamp = sendsPreamp,
        )
    }

    // 3. Per-band acoustic excursion & sharp resonance checks.
    val active = finiteBands
    val maxSingleBoost = active.filter { it.type.usesGain }.maxOfOrNull { it.gain } ?: 0.0
    val minSingleCut = active.filter { it.type.usesGain }.minOfOrNull { it.gain } ?: 0.0

    if (maxSingleBoost > DANGER_BAND_BOOST_DB) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Extreme band boost (+${formatCompact(maxSingleBoost, 1)} dB)",
          "Single-band boosts above +10 dB risk heavy distortion and driver overload at loud volumes.",
        )
    } else if (maxSingleBoost > CAUTION_BAND_BOOST_DB) {
      findings +=
        SafetyFinding(
          SafetyLevel.Caution,
          "High single-band boost (+${formatCompact(maxSingleBoost, 1)} dB)",
          "Check listening volume first; boosts above +8 dB can saturate micro-drivers.",
        )
    }

    if (minSingleCut < DANGER_BAND_CUT_DB) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Extreme cut (${formatCompact(minSingleCut, 1)} dB)",
          "Cuts below -15 dB are outside typical hardware filter precision limits.",
        )
    }

    val heavySub = active.firstOrNull { it.type.usesGain && it.freq < SUB_BASS_HZ && it.gain > CAUTION_BAND_BOOST_DB }
    if (heavySub != null) {
      findings +=
        SafetyFinding(
          SafetyLevel.Caution,
          "Heavy sub-bass boost at ${formatCompact(heavySub.freq, 0)} Hz",
          "Large boosts below 60 Hz increase IEM diaphragm excursion — start playback at low volume.",
        )
    }

    val resonant: (EqBand) -> Boolean = { b ->
      (b.type.usesGain && b.gain > HIGH_Q_MIN_GAIN_DB) || b.type == FilterType.LPF || b.type == FilterType.HPF || b.type == FilterType.BPF
    }
    val extremeRing = active.firstOrNull { resonant(it) && it.q > DANGER_HIGH_Q }
    val sharpRing = active.firstOrNull { resonant(it) && it.q > CAUTION_HIGH_Q }
    if (extremeRing != null) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Extreme Q resonance (Q ${formatCompact(extremeRing.q, 1)} at ${formatCompact(extremeRing.freq, 0)} Hz)",
          "Narrow high-Q positive boosts can ring loudly and cause harsh ear-piercing spikes.",
        )
    } else if (sharpRing != null) {
      findings +=
        SafetyFinding(
          SafetyLevel.Caution,
          "Narrow resonant peak (Q ${formatCompact(sharpRing.q, 1)} at ${formatCompact(sharpRing.freq, 0)} Hz)",
          "Verify this narrow boost at low volume before normal listening.",
        )
    }

    // 4. Device constraint overflow / experimental protocol checks.
    if (constraints != null) {
      val overGain = active.any { it.type.usesGain && (it.gain > constraints.maxGain || it.gain < constraints.minGain) }
      if (overGain) {
        findings +=
          SafetyFinding(
            SafetyLevel.Caution,
            "Exceeds device gain range",
            "Device limits gain to ${formatCompact(constraints.minGain)}..${formatCompact(constraints.maxGain)} dB; OpenEQ will clamp automatically.",
          )
      }
      if (active.size > constraints.maxFilters) {
        findings +=
          SafetyFinding(
            SafetyLevel.Caution,
            "More bands than hardware supports (${active.size}/${constraints.maxFilters})",
            "Only the first ${constraints.maxFilters} active bands will be sent to this device.",
          )
      }
    }

    if (experimentalDevice) {
      findings +=
        SafetyFinding(
          SafetyLevel.Danger,
          "Experimental device protocol",
          "This device's write protocol is marked experimental. Lower volume first and keep your pre-edit backup handy.",
        )
    }

    val worst =
      when {
        findings.any { it.level == SafetyLevel.Danger } -> SafetyLevel.Danger
        findings.any { it.level == SafetyLevel.Caution } -> SafetyLevel.Caution
        else -> SafetyLevel.Safe
      }
    return SafetyAssessment(
      level = worst,
      peakFilterBoostDb = roundTo(peakBoost, 2),
      netPeakDb = roundTo(netPeak, 2),
      recommendedPreampDb = recommendedPreamp,
      findings = findings,
      hasHardBlock = hardBlock,
    )
  }

  /** Safe clamp helper for user or AI generated bands before previewing or pushing. */
  fun clampSafe(
    bands: List<EqBand>,
    constraints: DeviceConstraints? = null,
  ): List<EqBand> {
    val minG = constraints?.minGain ?: -12.0
    val maxG = constraints?.maxGain ?: 12.0
    val minQ = constraints?.minQ ?: 0.1
    val maxQ = constraints?.maxQ ?: 10.0
    val allowedTypes = constraints?.types ?: FilterType.entries.toSet()
    val maxBands = constraints?.maxFilters ?: 20
    return bands
      .take(maxBands)
      .map { band ->
        val safeType = if (band.type in allowedTypes) band.type else FilterType.PK
        val safeFreq = if (band.freq.isFinite()) band.freq.coerceIn(20.0, 20_000.0) else 1000.0
        val safeGain =
          if (safeType.usesGain && band.gain.isFinite()) band.gain.coerceIn(minG, maxG) else 0.0
        val safeQ = if (band.q.isFinite()) band.q.coerceIn(minQ, maxQ) else 1.0
        val candidate = band.copy(type = safeType, freq = roundTo(safeFreq, 1), gain = roundTo(safeGain, 2), q = roundTo(safeQ, 2))
        if (BiquadMath.coefficients(candidate).isStable) candidate else EqBand.Reset
      }
  }

  fun isSignificantDiff(a: Double, b: Double): Boolean = abs(a - b) > 0.05
}
