@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.openeq.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.energyDarkColorScheme
import io.github.raghavsatyadev.appkit.energy.energyLightColorScheme
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.BrandPalette
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveAppTheme

/**
 * Google AI-Era Borealis acoustic studio identity:
 * - Pure OLED `#000000` night / `#FFFFFF` day canvas with quiet smoked/frost glass panels.
 * - Signature Aqua hue (`EnergyHue.Aqua`) for precision acoustics, selection, and navigation.
 * - Cobalt (`EnergyHue.Cobalt`) for AI Taste Tuner & reference target curves.
 * - Gold (`EnergyHue.Gold`) for headroom/caution and Coral (`EnergyHue.Coral`) for clipping/danger.
 */
val OpenEqHue = EnergyHue.Aqua

private val OpenEqDarkScheme =
  energyDarkColorScheme(
    hue = OpenEqHue,
    secondary = EnergyHue.Cobalt,
    tertiary = EnergyHue.Gold,
  )

private val OpenEqLightScheme =
  energyLightColorScheme(
    hue = OpenEqHue,
    secondary = EnergyHue.Cobalt,
    tertiary = EnergyHue.Gold,
  )

val OpenEqPalette =
  BrandPalette(
    primaryLight = OpenEqHue.ink,
    primaryDark = OpenEqHue.darkInk,
    secondaryLight = EnergyHue.Cobalt.ink,
    secondaryDark = EnergyHue.Cobalt.darkInk,
    tertiaryLight = EnergyHue.Gold.ink,
    tertiaryDark = EnergyHue.Gold.darkInk,
    errorLight = EnergyHue.Coral.ink,
    errorDark = EnergyHue.Coral.darkInk,
    surfaceLight = Color.White,
    surfaceDark = Color.Black,
    inkLight = Color(0xFF0A0F15),
    inkDark = Color(0xFFF3F6FA),
  )

/** Semantic acoustic & hardware status tokens aligned to Borealis hues. */
object OpenEqAccents {
  fun linkedColor(dark: Boolean): Color = if (dark) EnergyHue.Emerald.darkInk else EnergyHue.Emerald.ink
  fun linkedContainer(dark: Boolean): Color =
    EnergyHue.Emerald.core.copy(alpha = if (dark) 0.16f else 0.12f)
  fun cautionColor(dark: Boolean): Color = if (dark) EnergyHue.Gold.darkInk else EnergyHue.Gold.ink
  fun cautionContainer(dark: Boolean): Color =
    EnergyHue.Gold.core.copy(alpha = if (dark) 0.16f else 0.14f)
  fun targetCurve(dark: Boolean): Color = if (dark) EnergyHue.Cobalt.darkInk else EnergyHue.Cobalt.ink
  fun measuredCurve(dark: Boolean): Color = if (dark) Color(0xFFB5C0CE) else Color(0xFF566373)

  /** Solid stand-in for the luminous EQ curve gradient: legend dots and R channel. */
  fun eqCurve(dark: Boolean): Color = if (dark) EnergyHue.Aqua.darkInk else EnergyHue.Aqua.ink
}

/** Segmented grouped-list corner shapes (24dp outer, 6dp inner). */
fun segmentedItemShape(index: Int, count: Int): RoundedCornerShape {
  if (count <= 1) return RoundedCornerShape(24.dp)
  return when (index) {
    0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(6.dp)
  }
}

@Composable
fun OpenEqTheme(
  mode: AppThemeMode,
  content: @Composable () -> Unit,
) {
  val scheme = if (mode.isDark) OpenEqDarkScheme else OpenEqLightScheme
  CompositionLocalProvider(LocalAppEnergyHue provides OpenEqHue) {
    ExpressiveAppTheme(
      mode = mode,
      colorScheme = scheme,
      content = content,
    )
  }
}

@Composable
fun OpenEqPreview(
  dark: Boolean = false,
  content: @Composable () -> Unit,
) {
  OpenEqTheme(mode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT, content = content)
}
