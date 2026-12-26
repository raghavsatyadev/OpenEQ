package io.github.raghavsatyadev.openeq.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.BrandPalette
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveAppTheme

/**
 * Acoustic mastering desk & studio analyzer palette:
 * - Warm studio parchment light canvas (#FBF8F4) & rich acoustic dusk dark canvas (#191614).
 * - Studio Vermilion / Copper brand seed (#C84B2A light, #FF9E82 dark) for primary CTA & active nodes.
 * - Explicit Cobalt Reference secondary (#2A64C5 / #9CC0FF) for target curves.
 * - Warm Amber tertiary (#A6690B / #F6BA4F) for headroom caution.
 * - EQ curve, delta ribbon and page wash gradients live in [OpenEqGradients].
 */
val OpenEqPalette =
  BrandPalette(
    primaryLight = Color(0xFFC84B2A),
    primaryDark = Color(0xFFFF9E82),
    secondaryLight = Color(0xFF2A64C5),
    secondaryDark = Color(0xFF9CC0FF),
    tertiaryLight = Color(0xFFA6690B),
    tertiaryDark = Color(0xFFF6BA4F),
    errorLight = Color(0xFFBA1A1A),
    errorDark = Color(0xFFFFB4AB),
    surfaceLight = Color(0xFFFBF8F4),
    surfaceDark = Color(0xFF191614),
    inkLight = Color(0xFF1D1916),
    inkDark = Color(0xFFEEE8E2),
  )

/** Semantic acoustic & hardware status tokens (explicitly authored for both light and dark). */
object OpenEqAccents {
  fun linkedColor(dark: Boolean): Color = if (dark) Color(0xFF7AD8A8) else Color(0xFF1F7A52)
  fun linkedContainer(dark: Boolean): Color = if (dark) Color(0xFF1B3A2B) else Color(0xFFD9F3E6)
  fun cautionColor(dark: Boolean): Color = if (dark) Color(0xFFF6BA4F) else Color(0xFF7A4600)
  fun cautionContainer(dark: Boolean): Color = if (dark) Color(0xFF3A2B12) else Color(0xFFFFEED0)
  fun targetCurve(dark: Boolean): Color = if (dark) Color(0xFF8BB8FF) else Color(0xFF245AB8)
  fun measuredCurve(dark: Boolean): Color = if (dark) Color(0xFFCBC1B8) else Color(0xFF6B5F57)

  /** Solid stand-in for the Aurora curve gradient: legend dots and the R channel. */
  fun eqCurve(dark: Boolean): Color = if (dark) Color(0xFFC48CB0) else Color(0xFFA9568C)
}

/** Segmented grouped-list corner shapes (24dp outer, 4dp inner, 2dp gap per M3E). */
fun segmentedItemShape(index: Int, count: Int): RoundedCornerShape {
  if (count <= 1) return RoundedCornerShape(24.dp)
  return when (index) {
    0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
  }
}

@Composable
fun OpenEqTheme(
  mode: AppThemeMode,
  content: @Composable () -> Unit,
) {
  ExpressiveAppTheme(mode = mode, palette = OpenEqPalette, content = content)
}

@Composable
fun OpenEqPreview(
  dark: Boolean = false,
  content: @Composable () -> Unit,
) {
  OpenEqTheme(mode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT, content = content)
}
