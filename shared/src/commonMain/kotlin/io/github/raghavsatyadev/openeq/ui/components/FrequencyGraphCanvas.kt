package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.rememberEnergyTime
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.FrMath
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.dsp.TargetAdjustment
import io.github.raghavsatyadev.openeq.dsp.formatSigned
import io.github.raghavsatyadev.openeq.dsp.roundTo
import io.github.raghavsatyadev.openeq.ui.defaultStarterBands
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqAccents
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqGradients
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val GRID_FREQS = listOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 20_000.0)
private val GRID_LABELS = listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k")
private val DB_TICKS = listOf(-12.0, -6.0, 0.0, 6.0, 12.0)

/**
 * Interactive logarithmic FR + PEQ Studio Canvas (20 Hz–20 kHz).
 * Drag PEQ nodes directly on the graph to adjust frequency (log X) and gain (dB Y).
 */
@Composable
fun FrequencyGraphCard(
  iem: FrCurve,
  target: FrCurve,
  targetAdjustment: TargetAdjustment,
  normalization: Normalization,
  bands: List<EqBand>,
  preampDb: Double,
  minGain: Double = -12.0,
  maxGain: Double = 12.0,
  selectedBandIndex: Int?,
  showMeasured: Boolean,
  showTarget: Boolean,
  showEqCurve: Boolean,
  showDeltaFill: Boolean,
  showChannelsLR: Boolean,
  liveSweepHz: Double?,
  darkTheme: Boolean,
  compact: Boolean = false,
  /** False when the graph is pinned: a vertical touch drag then moves a node instead of scrolling the page. */
  inScrollContainer: Boolean = true,
  morphGeneration: Long = 0L,
  onSelectBand: (Int?) -> Unit,
  onDragBand: (index: Int, freqHz: Double, gainDb: Double) -> Unit,
  onToggleOverlay: (measured: Boolean?, target: Boolean?, eq: Boolean?, delta: Boolean?, lr: Boolean?) -> Unit,
  onCycleNormalization: () -> Unit = {},
  onOpenCurvePicker: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val textMeasurer = rememberTextMeasurer(cacheSize = 16)
  val gridFreqs = remember { BiquadMath.logGrid(count = 180) }
  val adjustedTarget = remember(target, targetAdjustment) { FrMath.adjustTarget(target, targetAdjustment) }

  val normIem = remember(iem, normalization) { FrMath.normalize(iem, normalization) }
  val measuredLevels = remember(normIem, gridFreqs) { FrMath.sample(normIem.points, gridFreqs) }
  val leftLevels =
    remember(normIem, showChannelsLR, gridFreqs) {
      if (!showChannelsLR || normIem.left == null) null else FrMath.sample(normIem.left, gridFreqs)
    }
  val rightLevels =
    remember(normIem, showChannelsLR, gridFreqs) {
      if (!showChannelsLR || normIem.right == null) null else FrMath.sample(normIem.right, gridFreqs)
    }
  val targetLevels =
    remember(adjustedTarget, normalization, gridFreqs) {
      FrMath.sample(FrMath.normalize(adjustedTarget, normalization).points, gridFreqs)
    }
  val eqDeltaLevels =
    remember(bands, gridFreqs) { BiquadMath.response(bands, gridFreqs, preamp = 0.0) }
  var draggingIndex by remember { mutableStateOf<Int?>(null) }
  val morphed =
    rememberMorphedCurve(
      targetLevels = eqDeltaLevels,
      targetBands = bands,
      morphGeneration = morphGeneration,
      immediate = draggingIndex != null,
    )
  val eqResultLevels =
    remember(measuredLevels, morphed.levels, showMeasured) {
      DoubleArray(gridFreqs.size) { i ->
        if (showMeasured) measuredLevels[i] + morphed.levels[i] else morphed.levels[i]
      }
    }

  val latestBands by rememberUpdatedState(bands)
  val latestSelectedBandIndex by rememberUpdatedState(selectedBandIndex)
  val latestInScroll by rememberUpdatedState(inScrollContainer)
  val latestMinGain by rememberUpdatedState(minGain)
  val latestMaxGain by rememberUpdatedState(maxGain)
  val latestOnDrag by rememberUpdatedState(onDragBand)
  val latestOnSelect by rememberUpdatedState(onSelectBand)

  val padL = 34.dp
  val padR = 10.dp
  val padT = 10.dp
  val padB = 22.dp
  val measuredColor = OpenEqAccents.measuredCurve(darkTheme)
  val targetColor = OpenEqAccents.targetCurve(darkTheme)
  val eqColor = OpenEqAccents.eqCurve(darkTheme)
  val gridColor = scheme.outlineVariant.copy(alpha = 0.55f)
  val zeroLineColor = scheme.outline.copy(alpha = 0.55f)
  val labelStyle =
    TextStyle(
      color = scheme.onSurfaceVariant,
      fontSize = 10.sp,
      fontWeight = FontWeight.Medium,
      fontFeatureSettings = "tnum",
    )

  val appHue = LocalAppEnergyHue.current
  val graphTime = rememberEnergyTime(morphGeneration)
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    hue = appHue,
    glow = { 0.72f },
  ) {
    val pad = if (compact) 10.dp else 14.dp
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .aurora(hue = { appHue }, shape = AuroraShape.HORIZON, time = graphTime, gain = { 0.36f })
          .padding(vertical = pad),
      verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
      Column(Modifier.fillMaxWidth().padding(horizontal = pad), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = iem.displayName,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = scheme.onSurface,
        )
        val normLabel =
          if (normalization.mode == io.github.raghavsatyadev.openeq.dsp.NormalizeMode.Midrange) "Midrange"
          else "${normalization.freq.toInt()} Hz"
        Text(
          text = "vs ${target.name} · Norm $normLabel · Preamp ${formatSigned(preampDb)} dB",
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = scheme.onSurfaceVariant,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = pad),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        GraphChip("IEM", showMeasured, measuredColor) { onToggleOverlay(!showMeasured, null, null, null, null) }
        GraphChip("Target", showTarget, targetColor) { onToggleOverlay(null, !showTarget, null, null, null) }
        GraphChip("EQ", showEqCurve, eqColor) { onToggleOverlay(null, null, !showEqCurve, null, null) }
        GraphChip("Delta", showDeltaFill, eqColor) { onToggleOverlay(null, null, null, !showDeltaFill, null) }
        if (iem.left != null && iem.right != null) {
          GraphChip("L/R", showChannelsLR, targetColor) { onToggleOverlay(null, null, null, null, !showChannelsLR) }
        }
        EnergyChip(onClick = onCycleNormalization, selected = false) {
          Text("Norm", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        }
        EnergyChip(onClick = onOpenCurvePicker, selected = false) {
          Text("Curves", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
        }
      }

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = pad)
            .flyTarget(OpenEqFlyKeys.BigGraph, pulseScale = 0.015f)
            .height(if (compact) 156.dp else 240.dp)
            .background(scheme.surfaceContainerLowest, RoundedCornerShape(16.dp))
            .padding(4.dp)
      ) {
        Canvas(
          modifier =
            Modifier
              .fillMaxSize()
              .semantics {
                contentDescription =
                  "Frequency response graph for ${iem.displayName} compared to ${target.name} with ${bands.size} parametric EQ bands"
              }
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  val l = padL.toPx(); val t = padT.toPx()
                  val w = (size.width - l - padR.toPx()).coerceAtLeast(1f)
                  val h = (size.height - t - padB.toPx()).coerceAtLeast(1f)
                  val hit =
                    latestBands.indices
                      .minByOrNull { idx -> (offset - nodeCenter(latestBands[idx], l, t, w, h)).getDistance() }
                      ?.takeIf { idx -> (offset - nodeCenter(latestBands[idx], l, t, w, h)).getDistance() <= 30.dp.toPx() }
                  if (hit != null) latestOnSelect(hit)
                }
              }
              .pointerInput(Unit) {
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  val l = padL.toPx(); val t = padT.toPx()
                  val w = (size.width - l - padR.toPx()).coerceAtLeast(1f)
                  val h = (size.height - t - padB.toPx()).coerceAtLeast(1f)
                  val hit =
                    latestBands.indices
                      .minByOrNull { idx -> (down.position - nodeCenter(latestBands[idx], l, t, w, h)).getDistance() }
                      ?.takeIf { idx -> (down.position - nodeCenter(latestBands[idx], l, t, w, h)).getDistance() <= 36.dp.toPx() }
                      ?: return@awaitEachGesture
                  val grab = nodeCenter(latestBands[hit], l, t, w, h) - down.position
                  val isTouch = down.type == PointerType.Touch
                  val isAlreadySelected = hit == latestSelectedBandIndex
                  val slopChange =
                    awaitTouchSlopOrCancellation(down.id) { change, _ ->
                      val delta = change.position - down.position
                      if (!isTouch || !latestInScroll || isAlreadySelected || abs(delta.y) <= abs(delta.x)) change.consume()
                    } ?: return@awaitEachGesture
                  fun applyDrag(pos: Offset) {
                    val target = pos + grab
                    val freq = xToFreq((target.x - l).coerceIn(0f, w), w)
                    val band = latestBands.getOrNull(hit)
                    val gain = if (band != null && !band.type.usesGain) 0.0 else yToDb((target.y - t).coerceIn(0f, h), h, latestMinGain, latestMaxGain)
                    latestOnDrag(hit, roundTo(freq, 0), roundTo(gain, 1))
                  }
                  draggingIndex = hit
                  latestOnSelect(hit)
                  try {
                    applyDrag(slopChange.position)
                    drag(down.id) { change -> change.consume(); applyDrag(change.position) }
                  } finally { draggingIndex = null }
                }
              }
        ) {
          val padL = 34.dp.toPx()
          val padR = 10.dp.toPx()
          val padT = 10.dp.toPx()
          val padB = 22.dp.toPx()
          val plotW = (size.width - padL - padR).coerceAtLeast(1f)
          val plotH = (size.height - padT - padB).coerceAtLeast(1f)

          // Vertical log-frequency grid lines & labels
          GRID_FREQS.forEachIndexed { idx, hz ->
            val x = padL + freqToX(hz, plotW)
            drawLine(gridColor, Offset(x, padT), Offset(x, padT + plotH), strokeWidth = 1f)
            val measuredText = textMeasurer.measure(GRID_LABELS[idx], labelStyle)
            drawText(
              measuredText,
              topLeft = Offset((x - measuredText.size.width / 2f).coerceIn(0f, size.width - measuredText.size.width), padT + plotH + 4.dp.toPx()),
            )
          }

          // Horizontal dB ticks
          DB_TICKS.forEach { db ->
            val y = padT + dbToY(db, plotH)
            val isZero = db == 0.0
            drawLine(
              color = if (isZero) zeroLineColor else gridColor,
              start = Offset(padL, y),
              end = Offset(padL + plotW, y),
              strokeWidth = if (isZero) 1.5f else 1f,
              pathEffect = if (isZero) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
            val label = if (db > 0) "+${db.toInt()}" else "${db.toInt()}"
            val mt = textMeasurer.measure(label, labelStyle)
            drawText(mt, topLeft = Offset((padL - mt.size.width - 5.dp.toPx()).coerceAtLeast(0f), y - mt.size.height / 2f))
          }

          // Aurora Sage delta ribbon between EQ result and target/zero
          if (showDeltaFill && showEqCurve) {
            val fillPath = Path()
            gridFreqs.forEachIndexed { i, hz ->
              val x = padL + freqToX(hz, plotW)
              val y = padT + dbToY(eqResultLevels[i], plotH)
              if (i == 0) fillPath.moveTo(x, y) else fillPath.lineTo(x, y)
            }
            for (i in gridFreqs.lastIndex downTo 0) {
              val x = padL + freqToX(gridFreqs[i], plotW)
              val refDb = if (showTarget && showMeasured) targetLevels[i] else 0.0
              val y = padT + dbToY(refDb, plotH)
              fillPath.lineTo(x, y)
            }
            fillPath.close()
            drawPath(
              path = fillPath,
              brush = OpenEqGradients.eqDeltaFill(darkTheme, startX = padL, endX = padL + plotW),
            )
          }

          // Target curve (dashed Cobalt)
          if (showTarget) {
            drawCurvePath(gridFreqs, targetLevels, padL, padT, plotW, plotH, SolidColor(targetColor), 2.dp.toPx(), dashed = true)
          }

          // L / R channel curves if toggled
          if (leftLevels != null && rightLevels != null) {
            drawCurvePath(gridFreqs, leftLevels, padL, padT, plotW, plotH, SolidColor(targetColor), 1.3.dp.toPx(), alpha = 0.45f)
            drawCurvePath(gridFreqs, rightLevels, padL, padT, plotW, plotH, SolidColor(eqColor), 1.3.dp.toPx(), alpha = 0.45f)
          }

          // Measured IEM curve
          if (showMeasured) {
            drawCurvePath(gridFreqs, measuredLevels, padL, padT, plotW, plotH, SolidColor(measuredColor), 2.dp.toPx())
          }

          // EQ-adjusted result curve (hero Aurora Sage stroke + brief acoustic pulse while morphing)
          if (showEqCurve) {
            val eqBrush = OpenEqGradients.eqCurve(darkTheme, startX = padL, endX = padL + plotW)
            if (morphed.morphProgress < 0.99f) {
              val glow = sin(morphed.morphProgress.coerceIn(0f, 1f) * PI).toFloat()
              drawCurvePath(gridFreqs, eqResultLevels, padL, padT, plotW, plotH, eqBrush, 6.dp.toPx(), alpha = 0.24f * glow)
            }
            drawCurvePath(gridFreqs, eqResultLevels, padL, padT, plotW, plotH, eqBrush, 2.8.dp.toPx())
          }

          // Live sweep/tone cursor
          if (liveSweepHz != null && liveSweepHz in MIN_HZ..MAX_HZ) {
            val cx = padL + freqToX(liveSweepHz, plotW)
            drawLine(scheme.tertiary, Offset(cx, padT), Offset(cx, padT + plotH), strokeWidth = 2.dp.toPx())
          }

          // Interactive PEQ filter nodes (glide smoothly along with the morphed curve)
          morphed.bandPositions.forEach { node ->
            val bx = padL + freqToX(node.freq, plotW)
            val by = padT + dbToY(node.gain, plotH)
            val isSelected = node.index == selectedBandIndex
            val a = node.alpha.coerceIn(0f, 1f)
            val baseColor = if (!node.enabled) scheme.outline else scheme.primary
            val nodeColor = baseColor.copy(alpha = a)
            if (isSelected) drawCircle(baseColor.copy(alpha = 0.22f * a), radius = 15.dp.toPx(), center = Offset(bx, by))
            drawCircle(scheme.surfaceContainerLowest.copy(alpha = a), radius = if (isSelected) 9.dp.toPx() else 7.dp.toPx(), center = Offset(bx, by))
            drawCircle(
              color = nodeColor,
              radius = if (isSelected) 8.dp.toPx() else 6.dp.toPx(),
              center = Offset(bx, by),
              style = Stroke(width = if (node.enabled) 2.5.dp.toPx() else 1.5.dp.toPx()),
            )
            if (isSelected) drawCircle(nodeColor, radius = 3.5.dp.toPx(), center = Offset(bx, by))
          }
        }
      }
    }
  }
}

@Composable
private fun GraphChip(label: String, selected: Boolean, dot: Color, onClick: () -> Unit) {
  EnergyChip(
    selected = selected,
    onClick = onClick,
    leadingIcon = {
      Canvas(Modifier.size(8.dp)) {
        drawCircle(color = if (selected) dot else dot.copy(alpha = 0.35f), radius = 4.dp.toPx())
      }
    },
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
  }
}

@Preview(name = "Graph Light", widthDp = 412, heightDp = 340)
@Composable
private fun FrequencyGraphLightPreview() =
  OpenEqPreview(dark = false) {
    FrequencyGraphCard(
      iem = StarterLibrary.iems.first(),
      target = StarterLibrary.harmanInEar,
      targetAdjustment = TargetAdjustment(),
      normalization = Normalization(),
      bands = defaultStarterBands(),
      preampDb = -3.2,
      selectedBandIndex = 0,
      showMeasured = true,
      showTarget = true,
      showEqCurve = true,
      showDeltaFill = true,
      showChannelsLR = false,
      liveSweepHz = 1000.0,
      darkTheme = false,
      onSelectBand = {},
      onDragBand = { _, _, _ -> },
      onToggleOverlay = { _, _, _, _, _ -> },
    )
  }

@Preview(name = "Graph Dark", widthDp = 412, heightDp = 340)
@Composable
private fun FrequencyGraphDarkPreview() =
  OpenEqPreview(dark = true) {
    FrequencyGraphCard(
      iem = StarterLibrary.iems[1],
      target = StarterLibrary.harmanInEar,
      targetAdjustment = TargetAdjustment(),
      normalization = Normalization(),
      bands = defaultStarterBands(),
      preampDb = -4.5,
      selectedBandIndex = 1,
      showMeasured = true,
      showTarget = true,
      showEqCurve = true,
      showDeltaFill = true,
      showChannelsLR = false,
      liveSweepHz = null,
      darkTheme = true,
      onSelectBand = {},
      onDragBand = { _, _, _ -> },
      onToggleOverlay = { _, _, _, _, _ -> },
    )
  }
