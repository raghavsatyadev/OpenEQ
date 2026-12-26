package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlin.math.ln
import kotlin.math.pow

internal const val MIN_HZ = 20.0
internal const val MAX_HZ = 20_000.0
private const val MIN_DB = -18.0
private const val MAX_DB = 18.0

internal fun DrawScope.drawCurvePath(
  freqs: DoubleArray,
  levels: DoubleArray,
  padL: Float,
  padT: Float,
  plotW: Float,
  plotH: Float,
  brush: Brush,
  strokePx: Float,
  dashed: Boolean = false,
  alpha: Float = 1f,
) {
  val path = Path()
  freqs.forEachIndexed { i, hz ->
    val x = padL + freqToX(hz, plotW)
    val y = padT + dbToY(levels[i], plotH)
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  drawPath(
    path = path,
    brush = brush,
    alpha = alpha,
    style =
      Stroke(
        width = strokePx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null,
      ),
  )
}

internal fun nodeCenter(b: EqBand, padL: Float, padT: Float, width: Float, height: Float): Offset =
  Offset(padL + freqToX(b.freq, width), padT + dbToY(if (b.type.usesGain) b.gain else 0.0, height))

internal fun freqToX(freq: Double, width: Float): Float =
  ((ln(freq.coerceIn(MIN_HZ, MAX_HZ) / MIN_HZ) / ln(MAX_HZ / MIN_HZ)).toFloat()) * width

internal fun xToFreq(x: Float, width: Float): Double =
  MIN_HZ * (MAX_HZ / MIN_HZ).pow((x / width).coerceIn(0f, 1f).toDouble())

internal fun dbToY(db: Double, height: Float): Float =
  (((MAX_DB - db.coerceIn(MIN_DB, MAX_DB)) / (MAX_DB - MIN_DB)).toFloat()) * height

internal fun yToDb(y: Float, height: Float, minGain: Double, maxGain: Double): Double =
  (MAX_DB - (y / height).coerceIn(0f, 1f).toDouble() * (MAX_DB - MIN_DB)).coerceIn(minGain, maxGain)
