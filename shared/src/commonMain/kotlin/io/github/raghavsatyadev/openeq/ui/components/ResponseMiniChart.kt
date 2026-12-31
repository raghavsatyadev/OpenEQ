package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.rememberEnergyTime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.openeq.ai.OfflineTasteEngine
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.formatSigned
import io.github.raghavsatyadev.openeq.dsp.roundTo
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqGradients
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import kotlin.math.PI
import kotlin.math.sin

/** Fixed scale, so two charts can be compared by eye. */
private const val RANGE_DB = 12.0

private fun toneResponse(bands: List<EqBand>) = BiquadMath.response(bands, BiquadMath.logGrid(count = 96))

private fun DoubleArray.thirds(): List<Double> = toList().chunked(size / 3) { roundTo(it.average(), 1) + 0.0 }

/** Average change in dB of the bass, mids and treble. */
fun toneLevels(bands: List<EqBand>): List<Double> = toneResponse(bands).thirds()

/** Read-only picture of what an EQ does: above the line is louder, below is quieter. [previousBands] is dashed behind it. */
@Composable
fun ResponseMiniChart(
  bands: List<EqBand>,
  modifier: Modifier = Modifier,
  previousBands: List<EqBand>? = null,
  chartHeight: Dp = 56.dp,
  lineColor: Color = MaterialTheme.colorScheme.primary,
  labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  morphGeneration: Long = 0L,
  animateMorph: Boolean = false,
  lineBrush: Brush = SolidColor(lineColor),
  fillBrush: Brush = SolidColor(lineColor.copy(alpha = 0.18f)),
) {
  val response = remember(bands) { toneResponse(bands) }
  val morphed =
    if (animateMorph) {
      rememberMorphedCurve(response, bands, morphGeneration)
    } else {
      null
    }
  val displayLevels = morphed?.levels ?: response
  val morphProgress = morphed?.morphProgress ?: 1f
  val previous = remember(previousBands) { previousBands?.let(::toneResponse) }
  val description =
    remember(response) {
      val (bass, mids, treble) = response.thirds().map { "${formatSigned(it)} dB" }
      "EQ shape: bass $bass, mids $mids, treble $treble"
    }
  Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }) {
    Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
      fun y(db: Double) = (size.height * (0.5 - db.coerceIn(-RANGE_DB, RANGE_DB) / (2 * RANGE_DB))).toFloat()
      drawLine(labelColor.copy(alpha = 0.4f), Offset(0f, y(0.0)), Offset(size.width, y(0.0)), 1.dp.toPx())
      fun pathOf(levels: DoubleArray) =
        Path().apply {
          levels.forEachIndexed { i, db ->
            val x = size.width * i / (levels.size - 1)
            if (i == 0) moveTo(x, y(db)) else lineTo(x, y(db))
          }
        }
      previous?.let {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
        drawPath(pathOf(it), labelColor, style = Stroke(1.5.dp.toPx(), pathEffect = dash))
      }
      val line = pathOf(displayLevels)
      val fill =
        Path().apply {
          addPath(line)
          lineTo(size.width, y(0.0))
          lineTo(0f, y(0.0))
          close()
        }
      drawPath(fill, fillBrush)
      if (morphProgress < 0.99f) {
        val glow = sin(morphProgress.coerceIn(0f, 1f) * PI).toFloat()
        drawPath(line, lineBrush, alpha = 0.24f * glow, style = Stroke(5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
      }
      drawPath(line, lineBrush, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
      listOf("Bass", "Mids", "Treble").forEach {
        Text(it, style = MaterialTheme.typography.labelSmall, color = labelColor)
      }
    }
  }
}

/** Beginner graph: one chart of the current sound, without curves or controls. */
@Composable
fun CurrentSoundCard(
  name: String,
  bands: List<EqBand>,
  darkTheme: Boolean,
  modifier: Modifier = Modifier,
  morphGeneration: Long = 0L,
) {
  val appHue = LocalAppEnergyHue.current
  val time = rememberEnergyTime(morphGeneration)
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    hue = appHue,
    glow = { 0.72f },
  ) {
    Column(
      Modifier
        .fillMaxWidth()
        .aurora(hue = { appHue }, shape = AuroraShape.HORIZON, time = time, gain = { 0.40f })
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Your sound: $name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      Text(
        "Above the line is louder, below is quieter.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      ResponseMiniChart(
        bands = bands,
        modifier = Modifier.flyTarget(OpenEqFlyKeys.BigGraph, pulseScale = 0.015f),
        chartHeight = 140.dp,
        morphGeneration = morphGeneration,
        animateMorph = true,
        lineBrush = OpenEqGradients.eqCurve(darkTheme),
        fillBrush = OpenEqGradients.eqDeltaFill(darkTheme),
      )
    }
  }
}

@Preview(name = "Current Sound Light", widthDp = 412)
@Composable
private fun CurrentSoundLightPreview() = SoundPreview(dark = false)

@Preview(name = "Current Sound Dark", widthDp = 412)
@Composable
private fun CurrentSoundDarkPreview() = SoundPreview(dark = true)

@Composable
private fun SoundPreview(dark: Boolean) =
  OpenEqPreview(dark = dark) {
    val preset = OfflineTasteEngine.generate("more bass, less details").presets[1]
    CurrentSoundCard(preset.title, preset.bands, darkTheme = dark)
  }
