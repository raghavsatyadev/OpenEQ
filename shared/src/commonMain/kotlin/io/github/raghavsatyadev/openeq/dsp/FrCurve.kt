package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/**
 * A frequency response: an earphone measurement or a target. [points] is what the app draws and
 * equalises (the L/R average when both channels exist) and is always sorted by frequency.
 */
@Serializable
data class FrCurve(
  val name: String,
  val brand: String = "",
  val category: String = "",
  val isTarget: Boolean = false,
  val points: List<FrPoint> = emptyList(),
  val left: List<FrPoint>? = null,
  val right: List<FrPoint>? = null,
) {
  val displayName: String
    get() = if (brand.isBlank()) name else "$brand $name"

  /** Level at [freq], interpolated on a log-frequency axis; the end values hold outside the data. */
  fun levelAt(freq: Double): Double = FrMath.interpolate(points, freq)

  companion object {
    /** Builds a curve from two channels; [points] becomes their dB average. */
    fun ofChannels(
      name: String,
      left: List<FrPoint>,
      right: List<FrPoint>,
      brand: String = "",
      category: String = "",
    ): FrCurve {
      val l = FrMath.clean(left)
      val r = FrMath.clean(right)
      val average = l.map { FrPoint(it.freq, (it.db + FrMath.interpolate(r, it.freq)) / 2.0) }
      return FrCurve(name, brand, category, points = average, left = l, right = r)
    }
  }
}

/** How a curve is lined up vertically before it is drawn or compared. */
@Serializable
enum class NormalizeMode {
  /** The level at one frequency becomes the reference level. */
  Frequency,

  /** The average over the 300 Hz to 3 kHz midrange becomes the reference level. */
  Midrange,
}

@Serializable
data class Normalization(
  val mode: NormalizeMode = NormalizeMode.Frequency,
  val freq: Double = 500.0,
  val db: Double = 0.0,
)

/** User adjustments on top of a target. All zero leaves the target untouched. */
@Serializable
data class TargetAdjustment(
  /** Slope around 1 kHz; negative is darker. */
  val tiltDbPerOctave: Double = 0.0,
  /** Low shelf at 105 Hz. */
  val bassShelfDb: Double = 0.0,
  /** High shelf at 2.5 kHz. */
  val trebleShelfDb: Double = 0.0,
  /** Peak at 2.75 kHz. */
  val earGainDb: Double = 0.0,
) {
  val isNeutral: Boolean
    get() = this == TargetAdjustment()

  /** The adjustment's own level at [freq]. */
  fun levelAt(freq: Double): Double {
    val tilt = tiltDbPerOctave * log2(freq / TILT_PIVOT_HZ)
    return tilt + filters.sumOf { BiquadMath.magnitudeDb(it, freq, FS) }
  }

  private val filters: List<Biquad>
    get() = buildList {
      if (bassShelfDb != 0.0) {
        add(BiquadMath.coefficients(FilterType.LSQ, BASS_HZ, bassShelfDb, BASS_Q, FS))
      }
      if (trebleShelfDb != 0.0) {
        add(BiquadMath.coefficients(FilterType.HSQ, TREBLE_HZ, trebleShelfDb, TREBLE_Q, FS))
      }
      if (earGainDb != 0.0) {
        add(BiquadMath.coefficients(FilterType.PK, EAR_HZ, earGainDb, EAR_Q, FS))
      }
    }

  companion object {
    const val TILT_PIVOT_HZ = 1000.0
    const val BASS_HZ = 105.0
    const val BASS_Q = 0.71
    const val TREBLE_HZ = 2500.0
    const val TREBLE_Q = 0.42
    const val EAR_HZ = 2750.0
    const val EAR_Q = 1.0
    private const val FS = 96_000.0
  }
}

object FrMath {
  /** Drops unusable points, sorts by frequency and averages duplicates. */
  fun clean(points: List<FrPoint>): List<FrPoint> =
    points
      .filter { it.freq > 0.0 && it.freq.isFinite() && it.db.isFinite() }
      .groupBy { it.freq }
      .map { (freq, same) -> FrPoint(freq, same.sumOf { it.db } / same.size) }
      .sortedBy { it.freq }

  fun interpolate(
    points: List<FrPoint>,
    freq: Double,
  ): Double {
    if (points.isEmpty()) return 0.0
    if (freq <= points.first().freq) return points.first().db
    if (freq >= points.last().freq) return points.last().db
    var low = 0
    var high = points.size - 1
    while (high - low > 1) {
      val mid = (low + high) ushr 1
      if (points[mid].freq <= freq) low = mid else high = mid
    }
    val a = points[low]
    val b = points[high]
    val t = ln(freq / a.freq) / ln(b.freq / a.freq)
    return a.db + (b.db - a.db) * t
  }

  /** Levels of [points] at every frequency in [freqs]. */
  fun sample(
    points: List<FrPoint>,
    freqs: DoubleArray,
  ): DoubleArray = DoubleArray(freqs.size) { interpolate(points, freqs[it]) }

  /** [curve] on an even log-spaced grid (20 Hz to 20 kHz by default). */
  fun resample(
    curve: FrCurve,
    freqs: DoubleArray = BiquadMath.logGrid(),
  ): FrCurve =
    curve.copy(
      points = onGrid(curve.points, freqs),
      left = curve.left?.let { onGrid(it, freqs) },
      right = curve.right?.let { onGrid(it, freqs) },
    )

  private fun onGrid(
    points: List<FrPoint>,
    freqs: DoubleArray,
  ) = freqs.map { FrPoint(it, interpolate(points, it)) }

  /** The dB to add to [points] so that they meet [normalization]. */
  fun normalizationOffset(
    points: List<FrPoint>,
    normalization: Normalization,
  ): Double {
    if (points.isEmpty()) return 0.0
    val level =
      when (normalization.mode) {
        NormalizeMode.Frequency -> interpolate(points, normalization.freq)
        NormalizeMode.Midrange -> {
          val grid = BiquadMath.logGrid(300.0, 3000.0, 48)
          sample(points, grid).average()
        }
      }
    return normalization.db - level
  }

  /** Shifts the curve to [normalization]; both channels move with the average, so balance shows. */
  fun normalize(
    curve: FrCurve,
    normalization: Normalization,
  ): FrCurve = offset(curve, normalizationOffset(curve.points, normalization))

  fun offset(
    curve: FrCurve,
    db: Double,
  ): FrCurve =
    curve.copy(
      points = shift(curve.points, db),
      left = curve.left?.let { shift(it, db) },
      right = curve.right?.let { shift(it, db) },
    )

  private fun shift(
    points: List<FrPoint>,
    db: Double,
  ) = points.map { it.copy(db = it.db + db) }

  /** [target] with tilt, bass, treble and ear-gain preferences added. */
  fun adjustTarget(
    target: FrCurve,
    adjustment: TargetAdjustment,
  ): FrCurve {
    if (adjustment.isNeutral) return target
    // Sparse targets would draw a shelf as a few straight lines, so work on a dense grid.
    val dense = if (target.points.size < DENSE_POINTS) resample(target) else target
    return dense.copy(
      points = dense.points.map { it.copy(db = it.db + adjustment.levelAt(it.freq)) }
    )
  }

  fun adjustTarget(
    target: FrCurve,
    tiltDbPerOctave: Double,
    bassShelfDb: Double,
  ): FrCurve = adjustTarget(target, TargetAdjustment(tiltDbPerOctave, bassShelfDb))

  /** [curve] with an EQ applied: what the earphone does after equalising. */
  fun applyEq(
    curve: FrCurve,
    profile: EqProfile,
    includePreamp: Boolean = false,
    sampleRate: Double = BiquadMath.DEFAULT_SAMPLE_RATE,
  ): FrCurve {
    val source = if (curve.points.size < DENSE_POINTS) resample(curve) else curve
    fun eq(points: List<FrPoint>): List<FrPoint> {
      val freqs = DoubleArray(points.size) { points[it].freq }
      val preamp = if (includePreamp) profile.preamp else 0.0
      val levels = BiquadMath.response(profile.bands, freqs, preamp, sampleRate)
      return points.mapIndexed { i, p -> p.copy(db = p.db + levels[i]) }
    }
    return source.copy(
      points = eq(source.points),
      left = source.left?.let(::eq),
      right = source.right?.let(::eq),
    )
  }

  /** Gaussian smoothing over [octaves] (1/12 octave hides measurement noise without moving peaks). */
  fun smooth(
    points: List<FrPoint>,
    octaves: Double = 1.0 / 12.0,
  ): List<FrPoint> {
    if (points.size < 3 || octaves <= 0.0) return points
    val sigma = octaves / 2.0
    val reach = octaves * 1.5
    val positions = DoubleArray(points.size) { log2(points[it].freq) }
    var start = 0
    return points.mapIndexed { i, point ->
      while (positions[i] - positions[start] > reach) start++
      var weight = 0.0
      var sum = 0.0
      var j = start
      while (j < points.size && positions[j] - positions[i] <= reach) {
        val d = (positions[j] - positions[i]) / sigma
        val w = exp(-0.5 * d * d)
        weight += w
        sum += w * points[j].db
        j++
      }
      point.copy(db = sum / weight)
    }
  }

  /** Root mean square distance between two curves over 20 Hz to [maxFreq], levels lined up first. */
  fun rmsError(
    a: FrCurve,
    b: FrCurve,
    maxFreq: Double = 10_000.0,
  ): Double {
    val grid = BiquadMath.logGrid(max = maxFreq, count = 200)
    val diff = DoubleArray(grid.size) { a.levelAt(grid[it]) - b.levelAt(grid[it]) }
    val mean = diff.average()
    return sqrt(diff.sumOf { (it - mean) * (it - mean) } / diff.size)
  }

  private const val DENSE_POINTS = 120
}
