package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Biquads for DSP chips that want finished coefficients: b0, b1, b2, -a1, -a2 as 2.30 fixed point.
 *
 * Shelves use the slope form (Q is the shelf slope S), because that is what this firmware's own
 * apps send; OpenEQ's graph uses the Q form, so steep shelves differ slightly from the screen.
 */
internal object CoefficientEncoder {
  private const val ONE = 1_073_741_824.0

  /** Below this a steep shelf has no solution; the reference code then sends zeros (silence). */
  private const val MIN_RADICAND = 0.1

  private const val MAX_Q230 = 2.0 - (1.0 / ONE)
  private const val MIN_Q230 = -2.0
  private const val MIN_Q = 0.05
  private val IDENTITY = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0)

  fun encode(
    band: EqBand,
    sampleRate: Double,
  ): IntArray {
    val c = solve(band, sampleRate)
    // Scale b0, b1, b2 by ONE uniform factor if any numerator coefficient exceeds Q2.30 range.
    // Clamping b0/b1/b2 independently destroys DC cancellation and turns high shelves into huge bass boosts.
    val maxB = maxOf(abs(c[0]), abs(c[1]), abs(c[2]))
    val bScale = if (maxB > MAX_Q230) MAX_Q230 / maxB else 1.0
    val b0 = (c[0] * bScale).coerceIn(MIN_Q230, MAX_Q230)
    val b1 = (c[1] * bScale).coerceIn(MIN_Q230, MAX_Q230)
    val b2 = (c[2] * bScale).coerceIn(MIN_Q230, MAX_Q230)
    // Jury-stable filters satisfy |a2| < 1 and |a1| < 2, so -a1 and -a2 stay strictly within (-2, 2).
    val negA1 = (-c[3]).coerceIn(MIN_Q230, MAX_Q230)
    val negA2 = (-c[4]).coerceIn(MIN_Q230, MAX_Q230)
    return intArrayOf(
      (b0 * ONE).round(),
      (b1 * ONE).round(),
      (b2 * ONE).round(),
      (negA1 * ONE).round(),
      (negA2 * ONE).round(),
    )
  }

  /** The format ends at 2.0; strong high shelves need more and would saturate/clip. */
  fun overflows(
    band: EqBand,
    sampleRate: Double,
  ): Boolean = solve(band, sampleRate).any { abs(it) >= MAX_Q230 }

  private fun solve(
    band: EqBand,
    sampleRate: Double,
  ): DoubleArray {
    if (!band.enabled || !band.freq.isFinite() || !band.gain.isFinite() || !band.q.isFinite() || !sampleRate.isFinite() || sampleRate <= 0.0) {
      return IDENTITY
    }
    val safeFreq = band.freq.coerceIn(1.0, sampleRate * 0.499)
    val safeQ = maxOf(band.q, MIN_Q)
    val safeGain = band.gain.coerceIn(-24.0, 24.0)
    val a = 10.0.pow(safeGain / 40.0)
    val w = 2.0 * PI * safeFreq / sampleRate
    val sinW = sin(w)
    val cosW = cos(w)
    val alpha = sinW / (2.0 * safeQ)
    val b: DoubleArray
    val d: DoubleArray
    when (band.type) {
      FilterType.LSQ,
      FilterType.HSQ -> {
        val radicand = maxOf((a + 1.0 / a) * (1.0 / safeQ - 1.0) + 2.0, MIN_RADICAND)
        val width = 2.0 * sqrt(a) * (sinW / 2.0) * sqrt(radicand)
        val c = if (band.type == FilterType.LSQ) cosW else -cosW
        val side = if (band.type == FilterType.LSQ) 1.0 else -1.0
        b =
          doubleArrayOf(
            a * ((a + 1.0) - (a - 1.0) * c + width),
            side * 2.0 * a * ((a - 1.0) - (a + 1.0) * c),
            a * ((a + 1.0) - (a - 1.0) * c - width),
          )
        d =
          doubleArrayOf(
            (a + 1.0) + (a - 1.0) * c + width,
            side * -2.0 * ((a - 1.0) + (a + 1.0) * c),
            (a + 1.0) + (a - 1.0) * c - width,
          )
      }
      FilterType.LPF,
      FilterType.HPF -> {
        val low = band.type == FilterType.LPF
        val k = if (low) 1.0 - cosW else 1.0 + cosW
        b = doubleArrayOf(k / 2.0, if (low) k else -k, k / 2.0)
        d = doubleArrayOf(1.0 + alpha, -2.0 * cosW, 1.0 - alpha)
      }
      else -> {
        b = doubleArrayOf(1.0 + alpha * a, -2.0 * cosW, 1.0 - alpha * a)
        d = doubleArrayOf(1.0 + alpha / a, -2.0 * cosW, 1.0 - alpha / a)
      }
    }
    if (!d[0].isFinite() || abs(d[0]) < 1e-12) return IDENTITY
    val out = doubleArrayOf(b[0] / d[0], b[1] / d[0], b[2] / d[0], d[1] / d[0], d[2] / d[0])
    val a1 = out[3]
    val a2 = out[4]
    if (out.any { !it.isFinite() } || abs(a2) >= 1.0 || abs(a1) >= 1.0 + a2) return IDENTITY
    return out
  }
}
