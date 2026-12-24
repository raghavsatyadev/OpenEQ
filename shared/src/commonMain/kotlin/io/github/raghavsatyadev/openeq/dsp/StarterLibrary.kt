package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.exp
import kotlin.math.log2

/**
 * Curves the app ships with. The two reference targets come from the MIT-licensed AutoEq project;
 * everything else is generated from formulas below. The "IEM" curves are made up to show how the
 * app works: they are not measurements of any product. Real measurements are imported by the user.
 */
object StarterLibrary {
  const val CATEGORY_REFERENCE = "Reference target"
  const val CATEGORY_SYNTHETIC_TARGET = "Synthetic target"
  const val CATEGORY_SAMPLE = "Sample curve"

  val harmanInEar: FrCurve by lazy {
    reference("Harman IE 2019v2", ReferenceTargetData.harmanInEar2019)
  }

  /**
   * Diffuse field (ISO 11904-1). Flat to a loudspeaker, so most people tilt it down: pass
   * [diffuseFieldTilt] to [FrMath.adjustTarget] for a JM-1-like neutral.
   */
  val diffuseField: FrCurve by lazy {
    reference("Diffuse Field Tiltable", ReferenceTargetData.diffuseFieldIso)
  }

  /** Starting tilt and bass for [diffuseField]. */
  val diffuseFieldTilt = TargetAdjustment(tiltDbPerOctave = -1.0, bassShelfDb = 0.0)

  /** Generated neutral with flat bass and a moderate ear gain; not the published IEF file. */
  val iefNeutralStyle: FrCurve by lazy {
    synthetic("IEF-Neutral Style", CATEGORY_SYNTHETIC_TARGET, isTarget = true) { f ->
      bump(f, 2900.0, 1.15, 8.0) + bump(f, 5600.0, 0.7, 2.0) - bump(f, 14_000.0, 0.8, 5.0) -
        rolloff(f, 11_000.0, 3.0)
    }
  }

  val flat: FrCurve by lazy {
    synthetic("Flat", CATEGORY_SYNTHETIC_TARGET, isTarget = true) { 0.0 }
  }

  val targets: List<FrCurve> by lazy { listOf(harmanInEar, diffuseField, iefNeutralStyle, flat) }

  val iems: List<FrCurve> by lazy {
    listOf(
      synthetic("Reference Neutral IEM") { f ->
        shelf(f, 60.0, 1.5) + bump(f, 2800.0, 1.1, 7.5) + bump(f, 5200.0, 0.55, 2.5) +
          resonance(f, 3.0)
      },
      synthetic("Warm V-Shape IEM") { f ->
        shelf(f, 130.0, 8.5) - bump(f, 700.0, 1.2, 1.5) + bump(f, 2400.0, 0.9, 7.0) +
          bump(f, 6200.0, 0.4, 5.0) + resonance(f, 5.5)
      },
      synthetic("Harman-Tuned Planar IEM") { f ->
        shelf(f, 95.0, 7.0) - bump(f, 320.0, 1.3, 1.0) + bump(f, 2900.0, 1.0, 9.0) +
          bump(f, 5000.0, 0.45, 4.0) + bump(f, 10_500.0, 0.35, 3.0) + resonance(f, 4.0)
      },
      synthetic("Studio Monitor IEM") { f ->
        shelf(f, 75.0, 3.5) + bump(f, 220.0, 1.1, 1.0) + bump(f, 2200.0, 1.0, 6.0) -
          bump(f, 4300.0, 0.4, 2.0) + bump(f, 6800.0, 0.3, 3.0) + resonance(f, 2.0)
      },
    )
  }

  val all: List<FrCurve> by lazy { targets + iems }

  private fun reference(
    name: String,
    levels: DoubleArray,
  ): FrCurve {
    val grid = BiquadMath.logGrid(count = levels.size)
    return FrCurve(
      name = name,
      category = CATEGORY_REFERENCE,
      isTarget = true,
      points = List(levels.size) { FrPoint(grid[it], levels[it]) },
    )
  }

  private fun synthetic(
    name: String,
    category: String = CATEGORY_SAMPLE,
    isTarget: Boolean = false,
    level: (Double) -> Double,
  ): FrCurve {
    val zero = level(1000.0)
    return FrCurve(
      name = name,
      brand = if (isTarget) "" else "OpenEQ",
      category = category,
      isTarget = isTarget,
      points = BiquadMath.logGrid(count = 240).map { FrPoint(it, roundTo(level(it) - zero, 3)) },
    )
  }

  /** Bell of [height] dB around [centre], [width] octaves to its inflection point. */
  private fun bump(
    freq: Double,
    centre: Double,
    width: Double,
    height: Double,
  ): Double {
    val d = log2(freq / centre) / width
    return height * exp(-0.5 * d * d)
  }

  /** Smooth low shelf of [height] dB, half way at [corner]. */
  private fun shelf(
    freq: Double,
    corner: Double,
    height: Double,
  ): Double = height / (1.0 + exp(log2(freq / corner) * 2.2))

  /** The 8 kHz half-wave peak every coupler shows, then the usual top-octave fall. */
  private fun resonance(
    freq: Double,
    height: Double,
  ): Double = bump(freq, 8000.0, 0.16, height) - rolloff(freq, 13_000.0, 6.0)

  private fun rolloff(
    freq: Double,
    corner: Double,
    dbPerOctave: Double,
  ): Double = if (freq <= corner) 0.0 else log2(freq / corner) * dbPerOctave
}
