package io.github.raghavsatyadev.openeq.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.raghavsatyadev.appkit.energy.EnergyHue

/**
 * Luminous Borealis acoustic curves: Aqua -> Cobalt -> Violet spectral sweep across 20 Hz-20 kHz.
 * Page canvases remain pure #000000 / #FFFFFF (StageLight supplies atmospheric light at the shell).
 */
object OpenEqGradients {
  private val curveLight = listOf(EnergyHue.Aqua.ink, EnergyHue.Cobalt.ink, EnergyHue.Violet.ink)
  private val curveDark = listOf(EnergyHue.Emerald.core, EnergyHue.Aqua.core, EnergyHue.Cobalt.mid, EnergyHue.Violet.high)

  private val fillLight =
    listOf(
      EnergyHue.Aqua.core.copy(alpha = 0.16f),
      EnergyHue.Cobalt.core.copy(alpha = 0.20f),
      EnergyHue.Violet.core.copy(alpha = 0.22f),
    )
  private val fillDark =
    listOf(
      EnergyHue.Emerald.core.copy(alpha = 0.22f),
      EnergyHue.Aqua.core.copy(alpha = 0.26f),
      EnergyHue.Cobalt.core.copy(alpha = 0.22f),
      EnergyHue.Violet.core.copy(alpha = 0.18f),
    )

  /** Bass-to-treble EQ stroke between [startX] and [endX]; the defaults span the whole canvas. */
  fun eqCurve(dark: Boolean, startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY): Brush =
    Brush.horizontalGradient(if (dark) curveDark else curveLight, startX, endX)

  /** Translucent luminous ribbon under [eqCurve]. */
  fun eqDeltaFill(dark: Boolean, startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY): Brush =
    Brush.horizontalGradient(if (dark) fillDark else fillLight, startX, endX)

  internal fun ambientWash(dark: Boolean): Brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
}

/** Pure canvas pass-through: Borealis StageLight in OpenEqShell provides atmospheric light. */
fun Modifier.openEqAmbientWash(dark: Boolean): Modifier = this
