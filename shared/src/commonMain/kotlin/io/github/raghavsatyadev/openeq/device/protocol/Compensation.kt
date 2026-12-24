package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.FreqCompensation
import io.github.raghavsatyadev.openeq.device.catalog.QCompensation
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Corrects for firmware that realises another Q or frequency than the one it is sent, so the
 * hardware ends up with the curve on screen. "Out" is what to write, "in" undoes it on a read.
 */
class Compensation(
  private val model: ResolvedModel,
  private val qTypes: Set<FilterType> = setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ),
) {
  private val config = model.config

  fun freqOut(
    freq: Double,
    gain: Double = 0.0,
    type: FilterType = FilterType.PK,
    fs: Double? = null,
  ): Double {
    val sent =
      when (val rule = freqRule()) {
        null -> return freq
        is FreqCompensation.Ratio -> freq / rule.factor
        is FreqCompensation.ShelfSqrtA -> moveCorner(freq, 1 / corner(type, gain), fs ?: rule.fs)
      }
    return if (sent == freq) freq else sent.coerceIn(20.0, 20_000.0)
  }

  fun freqIn(
    freq: Double,
    gain: Double = 0.0,
    type: FilterType = FilterType.PK,
    fs: Double? = null,
  ): Double =
    when (val rule = freqRule()) {
      null -> freq
      is FreqCompensation.Ratio -> freq * rule.factor
      is FreqCompensation.ShelfSqrtA -> moveCorner(freq, corner(type, gain), fs ?: rule.fs)
    }

  /** [freq] is the frequency being written, not the one asked for. */
  fun qOut(
    q: Double,
    gain: Double,
    type: FilterType,
    freq: Double,
  ): Double {
    val ratio = qRatio(gain, type, freq)
    return if (ratio == 1.0) q else inRange(q / ratio)
  }

  fun qIn(
    q: Double,
    gain: Double,
    type: FilterType,
    freq: Double,
  ): Double = q * qRatio(gain, type, freq)

  /** True for shelves on firmware that reuses its peaking width for them. */
  fun fixesShelf(type: FilterType): Boolean = config.shelfCompensation == true && type.isShelf

  /** The Q to store so that the shelf gets slope [slope]. */
  fun shelfOut(
    slope: Double,
    gain: Double,
  ): Double {
    val a = amplitude(gain)
    val radicand = (a + 1 / a) * (1 / slope - 1) + 2
    return if (radicand > 0) inRange(1 / sqrt(radicand)) else model.constraints.minQ
  }

  fun shelfIn(
    q: Double,
    gain: Double,
  ): Double {
    val a = amplitude(gain)
    val denominator = 1 + (1 / (q * q) - 2) / (a + 1 / a)
    return if (denominator > 0) 1 / denominator else q
  }

  private fun inRange(q: Double) = q.coerceIn(model.constraints.minQ, model.constraints.maxQ)

  private fun freqRule(): FreqCompensation? =
    config.freqCompensation
      ?: if (config.compensate2X == true) FreqCompensation.Ratio(2.0) else null

  private fun qRatio(
    gain: Double,
    type: FilterType,
    freq: Double,
  ): Double {
    val rule = config.qCompensation
    if (rule == null || type !in qTypes) return 1.0
    return when (rule) {
      QCompensation.RbjGain -> 1 / amplitude(gain)
      is QCompensation.Constant -> rule.ratio
      is QCompensation.CosNyquist -> {
        if (freq <= 0) return 1.0
        val x = (freq / rule.designFs).coerceIn(0.0, 0.5 - 1e-9)
        rule.constant * cos(PI * x).pow(rule.exponent)
      }
    }
  }

  private fun amplitude(gain: Double) = 10.0.pow(abs(gain) / 40)

  private fun corner(
    type: FilterType,
    gain: Double,
  ): Double =
    when (type) {
      FilterType.LSQ -> sqrt(amplitude(gain))
      FilterType.HSQ -> 1 / sqrt(amplitude(gain))
      else -> 1.0
    }

  /** Shifts a corner by [factor] on the prewarped axis; past Nyquist only the ratio is left. */
  private fun moveCorner(
    freq: Double,
    factor: Double,
    fs: Double,
  ): Double =
    when {
      factor == 1.0 || freq <= 0 -> freq
      freq >= fs / 2 -> freq * factor
      else -> fs / PI * atan(tan(PI * freq / fs) * factor)
    }
}
