package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** The three Easy EQ sliders. Zero is no change. */
@Serializable
data class EasyEqState(
  /** Sub-bass and bass, dB. */
  val bass: Double = 0.0,
  /** Overall slope, dB per octave: negative is warmer, positive is brighter. */
  val tilt: Double = 0.0,
  /** Upper mids and treble, dB. */
  val brightness: Double = 0.0,
) {
  val isFlat: Boolean
    get() = bass == 0.0 && tilt == 0.0 && brightness == 0.0
}

/**
 * Turns the sliders into bands. Bass and Brightness are the bass and treble shelves squiglink-style
 * graph tools use for target preferences (105 Hz Q 0.71 and 2.5 kHz Q 0.42); Tilt is a wide shelf
 * pair fitted to a straight dB-per-octave line. Where the hardware lacks a shelf type, wide peaks
 * fitted to the same curves take over. All constants are per unit of slider travel.
 */
object EasyEqMapper {
  val BassRange = -12.0..12.0
  val TiltRange = -1.5..1.5
  val BrightnessRange = -12.0..12.0

  /** A band whose gain is [scale] times the slider value. */
  private class Shape(
    val type: FilterType,
    val freq: Double,
    val scale: Double,
    val q: Double,
  )

  private val bassShelf = listOf(Shape(FilterType.LSQ, 105.0, 1.0, 0.71))
  private val bassPeaks =
    listOf(Shape(FilterType.PK, 24.0, 0.94, 0.49), Shape(FilterType.PK, 67.0, 0.49, 0.99))
  private val bassPeak = listOf(Shape(FilterType.PK, 33.0, 1.055, 0.39))

  private val brightShelf = listOf(Shape(FilterType.HSQ, 2500.0, 1.0, 0.42))
  private val brightPeaks =
    listOf(Shape(FilterType.PK, 4500.0, 0.535, 0.33), Shape(FilterType.PK, 17_350.0, 0.88, 0.3))

  private val tiltLow = Shape(FilterType.LSQ, 130.0, -5.98, 0.32)
  private val tiltHigh = Shape(FilterType.HSQ, 4316.0, 4.22, 0.4)
  private val tiltPeaks =
    listOf(
      Shape(FilterType.PK, 20.0, -5.1, 0.33),
      Shape(FilterType.PK, 162.0, -1.98, 0.37),
      Shape(FilterType.PK, 4835.0, 1.58, 0.4),
      Shape(FilterType.PK, 17_850.0, 3.88, 0.3),
    )
  private val tiltPeakPair =
    listOf(Shape(FilterType.PK, 40.0, -5.03, 0.3), Shape(FilterType.PK, 11_540.0, 3.6, 0.3))

  /**
   * Bands for [state] on hardware that supports [types] and has [maxBands]. Sliders at zero add no
   * band. When the best fit needs more bands than there are, coarser versions are used, and in the
   * worst case the bands with the least gain are left out.
   */
  fun toBands(
    state: EasyEqState,
    types: Set<FilterType> = setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ),
    maxBands: Int = Int.MAX_VALUE,
  ): List<EqBand> {
    val low = FilterType.LSQ in types
    val high = FilterType.HSQ in types
    val fine =
      bands(state.bass, if (low) bassShelf else bassPeaks) +
        bands(state.tilt, if (low && high) listOf(tiltLow, tiltHigh) else tiltPeaks) +
        bands(state.brightness, if (high) brightShelf else brightPeaks)
    if (fine.size <= maxBands) return fine
    val coarse =
      bands(state.bass, if (low) bassShelf else bassPeak) +
        bands(state.tilt, if (low && high) listOf(tiltLow, tiltHigh) else tiltPeakPair) +
        bands(state.brightness, if (high) brightShelf else brightPeaks)
    if (coarse.size <= maxBands) return coarse
    val kept = coarse.sortedByDescending { abs(it.gain) }.take(maxBands.coerceAtLeast(0)).toSet()
    return coarse.filter { it in kept }
  }

  /** [toBands] as a profile with a safe preamp. */
  fun toProfile(
    state: EasyEqState,
    types: Set<FilterType> = setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ),
    maxBands: Int = Int.MAX_VALUE,
    name: String = "Easy EQ",
  ): EqProfile = EqProfile(name, bands = toBands(state, types, maxBands)).withAutoPreamp()

  private fun bands(
    value: Double,
    shapes: List<Shape>,
  ): List<EqBand> {
    if (value == 0.0) return emptyList()
    return shapes.map { EqBand(it.type, it.freq, roundTo(value * it.scale, 2), it.q) }
  }
}
