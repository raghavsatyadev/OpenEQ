package io.github.raghavsatyadev.openeq.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Curated stops from the @lutzvis Gradient Archive. Aurora Sage paints the EQ curve and its delta
 * ribbon; Ocean Cyan only tints page canvases, so it never competes with the cobalt target curve.
 */
private object AuroraSage {
  val Teal = Color(0xFF14404B)
  val Violet = Color(0xFF8466B6)
  val Orchid = Color(0xFFC48CB0)
  val Sage = Color(0xFFA0E27E)
  val Mint = Color(0xFFA7F69B)

  /** [Orchid] deepened for strokes on white, where the archive stop is under 3:1. */
  val OrchidInk = Color(0xFFA9568C)
}

private object OceanCyan {
  val Navy = Color(0xFF0F294A)
  val Blue = Color(0xFF2B7DC2)
  val Sky = Color(0xFF87D3F2)
}

object OpenEqGradients {
  // Each theme uses only the stops that stay at least 3:1 against the plot background.
  private val curveLight = listOf(AuroraSage.Teal, AuroraSage.Violet, AuroraSage.OrchidInk)
  private val curveDark = listOf(AuroraSage.Violet, AuroraSage.Orchid, AuroraSage.Sage, AuroraSage.Mint)

  // Fills sit under the curves, so every archive stop can appear at low alpha.
  private val fillLight =
    listOf(
      AuroraSage.Teal.copy(alpha = 0.16f),
      AuroraSage.Violet.copy(alpha = 0.18f),
      AuroraSage.Orchid.copy(alpha = 0.24f),
      AuroraSage.Sage.copy(alpha = 0.32f),
      AuroraSage.Mint.copy(alpha = 0.32f),
    )
  private val fillDark =
    listOf(
      AuroraSage.Teal.copy(alpha = 0.50f),
      AuroraSage.Violet.copy(alpha = 0.28f),
      AuroraSage.Orchid.copy(alpha = 0.22f),
      AuroraSage.Sage.copy(alpha = 0.18f),
      AuroraSage.Mint.copy(alpha = 0.18f),
    )

  // Starts clear so there is no seam under the opaque top app bar.
  private val washLight =
    arrayOf(
      0f to OceanCyan.Sky.copy(alpha = 0f),
      0.4f to OceanCyan.Sky.copy(alpha = 0.20f),
      1f to OceanCyan.Blue.copy(alpha = 0.10f),
    )
  private val washDark =
    arrayOf(
      0f to OceanCyan.Blue.copy(alpha = 0f),
      0.4f to OceanCyan.Blue.copy(alpha = 0.08f),
      1f to OceanCyan.Navy.copy(alpha = 0.30f),
    )

  /** Bass-to-treble EQ stroke between [startX] and [endX]; the defaults span the whole canvas. */
  fun eqCurve(dark: Boolean, startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY): Brush =
    Brush.horizontalGradient(if (dark) curveDark else curveLight, startX, endX)

  /** Translucent ribbon under [eqCurve]. */
  fun eqDeltaFill(dark: Boolean, startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY): Brush =
    Brush.horizontalGradient(if (dark) fillDark else fillLight, startX, endX)

  internal fun ambientWash(dark: Boolean): Brush =
    Brush.verticalGradient(*(if (dark) washDark else washLight))
}

/**
 * Static Ocean Cyan tint for a page canvas. It has no motion, so reduced motion needs no variant,
 * and at its strongest point text and accent roles stay at least 4.5:1 in both themes.
 */
fun Modifier.openEqAmbientWash(dark: Boolean): Modifier {
  val wash = OpenEqGradients.ambientWash(dark)
  return drawBehind { drawRect(wash) }
}
