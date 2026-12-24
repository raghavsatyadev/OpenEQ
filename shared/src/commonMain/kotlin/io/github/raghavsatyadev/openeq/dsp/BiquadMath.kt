package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Second-order section normalised to a0 = 1: `y = b0 x + b1 x1 + b2 x2 - a1 y1 - a2 y2`. */
data class Biquad(
  val b0: Double,
  val b1: Double,
  val b2: Double,
  val a1: Double,
  val a2: Double,
) {
  /** Jury stability test: poles stay strictly inside the unit circle and every coefficient is finite. */
  val isStable: Boolean
    get() =
      b0.isFinite() &&
        b1.isFinite() &&
        b2.isFinite() &&
        a1.isFinite() &&
        a2.isFinite() &&
        kotlin.math.abs(a2) < 1.0 &&
        kotlin.math.abs(a1) < 1.0 + a2

  companion object {
    val Identity = Biquad(1.0, 0.0, 0.0, 0.0, 0.0)
  }
}

/** RBJ cookbook biquads (the formulas the device firmwares and devicePEQ use) and their response. */
object BiquadMath {
  const val DEFAULT_SAMPLE_RATE = 48_000.0
  const val MIN_FREQ = 20.0
  const val MAX_FREQ = 20_000.0
  private const val MIN_Q = 0.01

  fun coefficients(
    band: EqBand,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): Biquad = coefficients(band.type, band.freq, band.gain, band.q, sampleRate)

  fun coefficients(
    type: FilterType,
    freq: Double,
    gainDb: Double,
    q: Double,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): Biquad {
    // Above Nyquist the bilinear transform folds back, so hold the corner just below it.
    val f = freq.coerceIn(1.0, sampleRate * 0.499)
    val w = 2.0 * PI * f / sampleRate
    val cosW = cos(w)
    val alpha = sin(w) / (2.0 * max(q, MIN_Q))
    val a = 10.0.pow(gainDb / 40.0)
    return when (type) {
      FilterType.PK ->
        normalized(
          1.0 + alpha * a, -2.0 * cosW, 1.0 - alpha * a,
          1.0 + alpha / a, -2.0 * cosW, 1.0 - alpha / a,
        )
      FilterType.LSQ -> {
        val s = 2.0 * sqrt(a) * alpha
        normalized(
          a * ((a + 1) - (a - 1) * cosW + s),
          2 * a * ((a - 1) - (a + 1) * cosW),
          a * ((a + 1) - (a - 1) * cosW - s),
          (a + 1) + (a - 1) * cosW + s,
          -2 * ((a - 1) + (a + 1) * cosW),
          (a + 1) + (a - 1) * cosW - s,
        )
      }
      FilterType.HSQ -> {
        val s = 2.0 * sqrt(a) * alpha
        normalized(
          a * ((a + 1) + (a - 1) * cosW + s),
          -2 * a * ((a - 1) + (a + 1) * cosW),
          a * ((a + 1) + (a - 1) * cosW - s),
          (a + 1) - (a - 1) * cosW + s,
          2 * ((a - 1) - (a + 1) * cosW),
          (a + 1) - (a - 1) * cosW - s,
        )
      }
      FilterType.LPF ->
        normalized(
          (1 - cosW) / 2, 1 - cosW, (1 - cosW) / 2,
          1 + alpha, -2 * cosW, 1 - alpha,
        )
      FilterType.HPF ->
        normalized(
          (1 + cosW) / 2, -(1 + cosW), (1 + cosW) / 2,
          1 + alpha, -2 * cosW, 1 - alpha,
        )
      FilterType.BPF -> normalized(alpha, 0.0, -alpha, 1 + alpha, -2 * cosW, 1 - alpha)
      FilterType.NO -> normalized(1.0, -2 * cosW, 1.0, 1 + alpha, -2 * cosW, 1 - alpha)
      FilterType.APF ->
        normalized(1 - alpha, -2 * cosW, 1 + alpha, 1 + alpha, -2 * cosW, 1 - alpha)
    }
  }

  private fun normalized(
    b0: Double,
    b1: Double,
    b2: Double,
    a0: Double,
    a1: Double,
    a2: Double,
  ) = Biquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)

  /** Level of [biquad] at [freq], in dB. Uses the sin² form, which stays exact at low frequencies. */
  fun magnitudeDb(
    biquad: Biquad,
    freq: Double,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): Double {
    val half = sin(PI * freq / sampleRate)
    val phi = 4.0 * half * half
    val (b0, b1, b2, a1, a2) = biquad
    val bSum = b0 + b1 + b2
    val aSum = 1.0 + a1 + a2
    val num = bSum * bSum + (b0 * b2 * phi - (b1 * (b0 + b2) + 4 * b0 * b2)) * phi
    val den = aSum * aSum + (a2 * phi - (a1 * (1.0 + a2) + 4 * a2)) * phi
    return 10.0 * log10(max(num, TINY) / max(den, TINY))
  }

  /** Combined level of all enabled [bands] at one frequency, preamp not included. */
  fun magnitudeDb(
    bands: List<EqBand>,
    freq: Double,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): Double =
    bands.sumOf { if (it.isAudible) magnitudeDb(coefficients(it, sampleRate), freq, sampleRate) else 0.0 }

  /** Combined response over [freqs] in dB, offset by [preamp]. */
  fun response(
    bands: List<EqBand>,
    freqs: DoubleArray,
    preamp: Double = 0.0,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): DoubleArray {
    val out = DoubleArray(freqs.size) { preamp }
    for (band in bands) {
      if (!band.isAudible) continue
      val biquad = coefficients(band, sampleRate)
      for (i in freqs.indices) out[i] += magnitudeDb(biquad, freqs[i], sampleRate)
    }
    return out
  }

  fun curve(
    profile: EqProfile,
    freqs: DoubleArray = logGrid(),
    includePreamp: Boolean = true,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): List<FrPoint> {
    val levels =
      response(profile.bands, freqs, if (includePreamp) profile.preamp else 0.0, sampleRate)
    return List(freqs.size) { FrPoint(freqs[it], levels[it]) }
  }

  /** Negative of the highest boost, rounded down to 0.1 dB; 0 when nothing is boosted. */
  fun autoPreamp(
    bands: List<EqBand>,
    sampleRate: Double = DEFAULT_SAMPLE_RATE,
  ): Double {
    // The grid can miss a narrow peak, so the band centres are checked too.
    val centres = bands.filter { it.isAudible }.map { it.freq.coerceIn(MIN_FREQ, MAX_FREQ) }
    val freqs = logGrid(count = 480) + centres.toDoubleArray()
    val peak = response(bands, freqs, sampleRate = sampleRate).maxOrNull() ?: 0.0
    return if (peak <= 0.005) 0.0 else floor(-peak * 10.0) / 10.0
  }

  /** [count] log-spaced frequencies from [min] to [max] Hz, both ends included. */
  fun logGrid(
    min: Double = MIN_FREQ,
    max: Double = MAX_FREQ,
    count: Int = 256,
  ): DoubleArray {
    if (count <= 1) return doubleArrayOf(min)
    val step = ln(max / min) / (count - 1)
    return DoubleArray(count) { i ->
      if (i == count - 1) max else min * kotlin.math.exp(step * i)
    }
  }

  /** Q for a bandwidth in octaves (`BW Oct` in EqualizerAPO files). */
  fun qFromOctaves(octaves: Double): Double {
    val p = 2.0.pow(octaves.coerceAtLeast(0.01))
    return sqrt(p) / (p - 1.0)
  }

  private const val TINY = 1e-30
}
