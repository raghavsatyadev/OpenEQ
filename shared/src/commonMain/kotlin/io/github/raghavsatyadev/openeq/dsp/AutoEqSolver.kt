package io.github.raghavsatyadev.openeq.dsp

import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.coroutines.ensureActive

/** Limits for [AutoEqSolver]; fill them from the connected device so the result can be sent as is. */
data class AutoEqConfig(
  val maxBands: Int = 10,
  val minFreq: Double = 20.0,
  val maxFreq: Double = 10_000.0,
  val minGain: Double = -12.0,
  val maxGain: Double = 12.0,
  val minQ: Double = 0.3,
  val maxQ: Double = 4.0,
  val filterTypes: Set<FilterType> = setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ),
  val sampleRate: Double = BiquadMath.DEFAULT_SAMPLE_RATE,
  /** Smoothing applied to the measurement first, in octaves; 0 keeps it raw. */
  val smoothingOctaves: Double = 1.0 / 12.0,
  val normalization: Normalization = Normalization(NormalizeMode.Midrange),
)

data class AutoEqResult(
  val profile: EqProfile,
  /** Weighted RMS distance to the target before and after, in dB. */
  val errorBefore: Double,
  val errorAfter: Double,
)

/**
 * Finds the bands that move a measurement onto a target. Bands are placed one at a time on the
 * largest remaining error, then all of them are refined together by coordinate descent on
 * log-frequency, gain and log-Q with shrinking steps.
 */
object AutoEqSolver {
  private const val GRID = 220
  private const val SHELF_Q = 0.71
  private const val MIN_USEFUL_GAIN = 0.2
  private const val MAX_ROUNDS = 90

  suspend fun solve(
    source: FrCurve,
    target: FrCurve,
    config: AutoEqConfig = AutoEqConfig(),
  ): AutoEqResult {
    val freqs = BiquadMath.logGrid(count = GRID)
    val smoothed = FrMath.smooth(source.points, config.smoothingOctaves)
    val from = FrMath.sample(smoothed, freqs)
    val to = FrMath.sample(target.points, freqs)
    val fromOffset = FrMath.normalizationOffset(smoothed, config.normalization)
    val toOffset = FrMath.normalizationOffset(target.points, config.normalization)
    val wanted = DoubleArray(freqs.size) { (to[it] + toOffset) - (from[it] + fromOffset) }
    return fit(wanted, freqs, config, name = "AutoEQ ${source.displayName} to ${target.name}")
  }

  /** Bands whose own response follows [curve] (for example an imported GraphicEQ preset). */
  suspend fun fitCurve(
    curve: List<FrPoint>,
    config: AutoEqConfig = AutoEqConfig(),
    name: String = "",
  ): AutoEqResult {
    val freqs = BiquadMath.logGrid(count = GRID)
    return fit(FrMath.sample(curve, freqs), freqs, config, name)
  }

  private suspend fun fit(
    wanted: DoubleArray,
    freqs: DoubleArray,
    config: AutoEqConfig,
    name: String,
  ): AutoEqResult {
    val work = Work(wanted, freqs, config)
    val before = sqrt(work.cost())
    repeat(config.maxBands) {
      coroutineContext.ensureActive()
      if (!work.addBand()) return@repeat
      work.refine(rounds = 6, startStep = 0.5)
    }
    coroutineContext.ensureActive()
    for (round in 0 until MAX_ROUNDS) {
      coroutineContext.ensureActive()
      if (!work.refineOnce()) break
    }
    val bands =
      work.bands
        .map {
          it.copy(freq = roundTo(it.freq, 0), gain = roundTo(it.gain, 1), q = roundTo(it.q, 2))
        }
        .filter { abs(it.gain) >= MIN_USEFUL_GAIN }
        .sortedBy { it.freq }
    val profile = EqProfile(name, bands = bands).withAutoPreamp(config.sampleRate)
    val after = sqrt(work.costOf(BiquadMath.response(bands, freqs, sampleRate = config.sampleRate)))
    return AutoEqResult(profile, before, after)
  }

  private class Work(
    val wanted: DoubleArray,
    val freqs: DoubleArray,
    val config: AutoEqConfig,
  ) {
    val bands = mutableListOf<EqBand>()
    private val curves = mutableListOf<DoubleArray>()
    private val total = DoubleArray(freqs.size)
    private var step = 0.35

    /** Full weight inside the range, half weight above 8 kHz where measurements are unreliable. */
    private val weights =
      DoubleArray(freqs.size) { i ->
        when {
          freqs[i] < config.minFreq || freqs[i] > config.maxFreq -> 0.0
          freqs[i] > 8_000.0 -> 0.5
          else -> 1.0
        }
      }
    private val weightSum = max(weights.sum(), 1e-9)
    private val lowestFreq = max(config.minFreq, BiquadMath.MIN_FREQ)
    private val highestFreq =
      config.maxFreq.coerceIn(lowestFreq + 1.0, minOf(BiquadMath.MAX_FREQ, config.sampleRate * 0.45))

    fun costOf(response: DoubleArray): Double {
      var sum = 0.0
      for (i in wanted.indices) {
        val e = wanted[i] - response[i]
        sum += weights[i] * e * e
      }
      return sum / weightSum
    }

    fun cost(): Double = costOf(total)

    private fun curveOf(band: EqBand): DoubleArray {
      val biquad = BiquadMath.coefficients(band, config.sampleRate)
      return DoubleArray(freqs.size) { BiquadMath.magnitudeDb(biquad, freqs[it], config.sampleRate) }
    }

    /** Cost if the band at [index] had the response [curve]; [index] == size means a new band. */
    private fun costWith(
      index: Int,
      curve: DoubleArray,
    ): Double {
      val old = curves.getOrNull(index)
      var sum = 0.0
      for (i in wanted.indices) {
        val e = wanted[i] - total[i] + (old?.get(i) ?: 0.0) - curve[i]
        sum += weights[i] * e * e
      }
      return sum / weightSum
    }

    fun addBand(): Boolean {
      val candidates = candidates()
      val best =
        candidates
          .map { it to curveOf(it) }
          .minByOrNull { (_, curve) -> costWith(bands.size, curve) } ?: return false
      if (costWith(bands.size, best.second) >= cost() - 1e-6) return false
      bands += best.first
      curves += best.second
      for (i in total.indices) total[i] += best.second[i]
      return true
    }

    /** One peak per run of same-signed error, plus a shelf at each end. */
    private fun candidates(): List<EqBand> = buildList {
      val error = DoubleArray(wanted.size) { if (weights[it] > 0) wanted[it] - total[it] else 0.0 }
      if (FilterType.PK in config.filterTypes) {
        var start = 0
        while (start < error.size) {
          val direction = sign(error[start])
          var end = start
          while (end + 1 < error.size && sign(error[end + 1]) == direction) end++
          if (direction != 0.0) {
            val peak = (start..end).maxBy { abs(error[it]) }
            val octaves = ln(freqs[end] / freqs[start]) / ln(2.0)
            val q = BiquadMath.qFromOctaves(max(octaves / 1.6, 0.1))
            add(limited(EqBand(FilterType.PK, freqs[peak], error[peak], q)))
          }
          start = end + 1
        }
      }
      fun average(range: ClosedFloatingPointRange<Double>): Double {
        val inside = freqs.indices.filter { weights[it] > 0 && freqs[it] in range }
        return if (inside.isEmpty()) 0.0 else inside.sumOf { error[it] } / inside.size
      }
      if (FilterType.LSQ in config.filterTypes && bands.none { it.type == FilterType.LSQ }) {
        for (corner in listOf(70.0, 105.0, 200.0)) {
          add(limited(EqBand(FilterType.LSQ, corner, average(20.0..corner), SHELF_Q)))
        }
      }
      if (FilterType.HSQ in config.filterTypes && bands.none { it.type == FilterType.HSQ }) {
        for (corner in listOf(4_000.0, 8_000.0)) {
          add(limited(EqBand(FilterType.HSQ, corner, average(corner..20_000.0), SHELF_Q)))
        }
      }
    }

    private fun limited(band: EqBand): EqBand {
      // Steep shelves ring and most firmwares cannot do them, so shelves stay at or below Q 1.
      val topQ = if (band.type.isShelf) minOf(config.maxQ, 1.0) else config.maxQ
      return band.copy(
        freq = band.freq.coerceIn(lowestFreq, highestFreq),
        gain = band.gain.coerceIn(config.minGain, config.maxGain),
        q = band.q.coerceIn(minOf(config.minQ, topQ), topQ),
      )
    }

    fun refine(
      rounds: Int,
      startStep: Double,
    ) {
      step = startStep
      repeat(rounds) { if (!refineOnce()) return }
      step = 0.35
    }

    /** One pass over every parameter; false once the steps are too small to matter. */
    fun refineOnce(): Boolean {
      var improved = false
      for (index in bands.indices) {
        for (parameter in 0..2) if (descend(index, parameter)) improved = true
      }
      if (!improved) step *= 0.5
      return step > 0.004
    }

    private fun descend(
      index: Int,
      parameter: Int,
    ): Boolean {
      var current = costWith(index, curves[index])
      var moved = false
      for (direction in doubleArrayOf(1.0, -1.0)) {
        while (true) {
          val band = limited(shifted(bands[index], parameter, direction * step))
          if (band == bands[index]) break
          val curve = curveOf(band)
          val next = costWith(index, curve)
          if (next >= current - 1e-9) break
          replace(index, band, curve)
          current = next
          moved = true
        }
        if (moved) break
      }
      return moved
    }

    private fun shifted(
      band: EqBand,
      parameter: Int,
      amount: Double,
    ): EqBand =
      when (parameter) {
        0 -> band.copy(freq = band.freq * exp(amount))
        1 -> band.copy(gain = band.gain + amount * 3.0)
        else -> band.copy(q = band.q * exp(amount))
      }

    private fun replace(
      index: Int,
      band: EqBand,
      curve: DoubleArray,
    ) {
      val old = curves[index]
      for (i in total.indices) total[i] += curve[i] - old[i]
      bands[index] = band
      curves[index] = curve
    }
  }
}
