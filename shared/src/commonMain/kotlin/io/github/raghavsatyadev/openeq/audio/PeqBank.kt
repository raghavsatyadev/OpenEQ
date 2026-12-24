package io.github.raghavsatyadev.openeq.audio

import io.github.raghavsatyadev.openeq.dsp.Biquad
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlin.math.abs
import kotlin.math.pow

/** The EQ a [PeqBank] should have. */
internal data class EqSetup(
  val bands: List<EqBand> = emptyList(),
  val preamp: Double = 0.0,
)

/** One fixed set of stereo filters in series, transposed direct form II. */
private class FilterChain(
  val setup: EqSetup,
  sampleRate: Double,
) {
  private val filters: List<Biquad> =
    setup.bands.filter { it.isAudible }.map { band ->
      val bq = BiquadMath.coefficients(band, sampleRate)
      if (bq.isStable) bq else Biquad.Identity
    }
  private val safePreamp = if (setup.preamp.isFinite()) setup.preamp.coerceIn(-24.0, 0.0) else 0.0
  private val gain = 10.0.pow(safePreamp / 20.0)

  /** Two values per filter and channel. */
  private val memory = DoubleArray(filters.size * 4)

  val preampGain: Double
    get() = gain

  fun process(
    input: Double,
    channel: Int,
  ): Double {
    var x = input * gain
    for (i in filters.indices) {
      val f = filters[i]
      val m = i * 4 + channel * 2
      val y = f.b0 * x + memory[m]
      memory[m] = f.b1 * x - f.a1 * y + memory[m + 1]
      memory[m + 1] = f.b2 * x - f.a2 * y
      x = y
    }
    return x
  }

  /** Values too small to hear would slow the processor down once the music stops. */
  fun flush() {
    for (i in memory.indices) {
      if (abs(memory[i]) < 1e-20 || !memory[i].isFinite()) memory[i] = 0.0
    }
  }
}

/** Real-time stereo EQ. Changes and the on/off switch fade over, so neither makes a click. */
internal class PeqBank(
  private val sampleRate: Double,
  setup: EqSetup,
  enabled: Boolean,
) {
  private val step = 1.0 / (sampleRate * FADE_SECONDS)
  private var chain = FilterChain(setup, sampleRate)
  private var next: FilterChain? = null
  private var nextShare = 0.0
  private var wet = if (enabled) 1.0 else 0.0

  /** Filters [left] and [right] in place. Changes arrive once per block. */
  fun process(
    left: DoubleArray,
    right: DoubleArray,
    setup: EqSetup,
    enabled: Boolean,
  ) {
    if (next == null && setup != chain.setup) {
      // Zeroed delay memory on the incoming chain prevents transient spikes when filter types/Qs change.
      next = FilterChain(setup, sampleRate)
      nextShare = 0.0
    }
    val wetTarget = if (enabled) 1.0 else 0.0
    for (i in left.indices) {
      // Keep the same headroom attenuation on bypass so toggling EQ A/B never causes a sudden volume jump.
      val dryL = left[i] * chain.preampGain
      val dryR = right[i] * chain.preampGain
      var wetL = chain.process(left[i], 0)
      var wetR = chain.process(right[i], 1)
      next?.let {
        nextShare = minOf(nextShare + step, 1.0)
        wetL += (it.process(left[i], 0) - wetL) * nextShare
        wetR += (it.process(right[i], 1) - wetR) * nextShare
        if (nextShare >= 1.0) {
          chain = it
          next = null
        }
      }
      wet = approach(wet, wetTarget, step)
      left[i] = dryL + (wetL - dryL) * wet
      right[i] = dryR + (wetR - dryR) * wet
    }
    chain.flush()
    next?.flush()
  }

  private companion object {
    const val FADE_SECONDS = 0.02
  }
}

/** [value] moved towards [target] by at most [step]. */
internal fun approach(
  value: Double,
  target: Double,
  step: Double,
): Double = if (value < target) minOf(value + step, target) else maxOf(value - step, target)
