package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.AppMotion
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.openeq.ai.OfflineTasteEngine
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/** Shared FlyToTarget source/target keys for OpenEQ's connected curve & preset motion. */
object OpenEqFlyKeys {
  const val LibraryTab = "openeq:library-tab"
  const val SaveAction = "openeq:save-action"
  const val TasteSaveAction = "openeq:taste-save-action"
  const val BigGraph = "openeq:big-graph"

  fun tasteTakeCurve(presetId: String): String = "openeq:taste-take:$presetId"
}

private val CHIP_GRID = BiquadMath.logGrid(count = 32)
private val GHOST_GRID = BiquadMath.logGrid(count = 48)
private const val MINI_RANGE_DB = 12.0
private const val MIN_FREQ_HZ = 20.0
private const val MAX_FREQ_HZ = 20_000.0

/**
 * Tap-through flying preset token (pure Box/Row/Canvas/Text — never Surface/Card so it never
 * blocks taps beneath the FlyToTarget overlay). Shows the actual saved EQ curve + short name.
 */
@Composable
fun SavedPresetCurveChip(
  name: String,
  bands: List<EqBand>,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val response = remember(bands) { BiquadMath.response(bands, CHIP_GRID, preamp = 0.0) }
  val shape = RoundedCornerShape(999.dp)
  Row(
    modifier =
      modifier
        .background(scheme.primaryContainer, shape)
        .border(1.5.dp, scheme.primary, shape)
        .padding(horizontal = 10.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Canvas(Modifier.size(width = 34.dp, height = 18.dp)) {
      drawMiniEqCurve(response, scheme.primary, scheme.onPrimaryContainer.copy(alpha = 0.35f), 2.dp.toPx())
    }
    Text(
      text = name.ifBlank { "Saved EQ" },
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = scheme.onPrimaryContainer,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 104.dp),
    )
  }
}

/**
 * Pure curve-trace flight token from a chosen 3-take card up into the hero frequency response
 * graph. Strictly acoustic curve geometry (no box chrome, no illustrations, tap-through).
 */
@Composable
fun TasteCurveGhostToken(
  bands: List<EqBand>,
  lineColor: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val response = remember(bands) { BiquadMath.response(bands, GHOST_GRID, preamp = 0.0) }
  Box(modifier = modifier.size(width = 132.dp, height = 42.dp)) {
    Canvas(Modifier.matchParentSize()) {
      drawMiniEqCurve(response, lineColor, lineColor.copy(alpha = 0.25f), 2.6.dp.toPx(), drawFill = true)
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniEqCurve(
  levels: DoubleArray,
  lineColor: Color,
  baselineColor: Color,
  strokePx: Float,
  drawFill: Boolean = false,
) {
  if (levels.size < 2) return
  fun y(db: Double): Float = (size.height * (0.5 - db.coerceIn(-MINI_RANGE_DB, MINI_RANGE_DB) / (2.0 * MINI_RANGE_DB))).toFloat()
  val zeroY = y(0.0)
  drawLine(baselineColor, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
  val line =
    Path().apply {
      levels.forEachIndexed { i, db ->
        val x = size.width * i / (levels.size - 1)
        if (i == 0) moveTo(x, y(db)) else lineTo(x, y(db))
      }
    }
  if (drawFill) {
    val fill =
      Path().apply {
        addPath(line)
        lineTo(size.width, zeroY)
        lineTo(0f, zeroY)
        close()
      }
    drawPath(fill, lineColor.copy(alpha = 0.2f))
  }
  drawPath(line, lineColor, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Interpolated band node position during a frequency-response curve morph. */
@Stable
data class MorphedBandNode(
  val index: Int,
  val freq: Double,
  val gain: Double,
  val enabled: Boolean,
  val alpha: Float,
)

/** Animated curve samples + filter node positions returned by [rememberMorphedCurve]. */
@Stable
data class MorphedCurveResult(
  val levels: DoubleArray,
  val bandPositions: List<MorphedBandNode>,
  val morphProgress: Float,
)

/**
 * Smoothly morphs a frequency response curve and its PEQ nodes using [AppMotion.spatial] whenever
 * [morphGeneration] advances (e.g. choosing one of the 3 AI Taste takes, AutoEQ, Reset Flat, or
 * loading a preset). Direct slider/canvas drags keep 0-frame latency; reduced motion snaps cleanly.
 */
@Composable
fun rememberMorphedCurve(
  targetLevels: DoubleArray,
  targetBands: List<EqBand>,
  morphGeneration: Long,
  animate: Boolean = true,
  immediate: Boolean = false,
): MorphedCurveResult {
  val enabled = animate && animationsEnabled()
  val progress = remember { Animatable(1f) }
  var lastGen by remember { mutableStateOf(morphGeneration) }
  var fromLevels by remember { mutableStateOf(targetLevels) }
  var toLevels by remember { mutableStateOf(targetLevels) }
  val targetNodes = remember(targetBands) { targetBands.toMorphedNodes() }
  var fromNodes by remember { mutableStateOf(targetNodes) }
  var toNodes by remember { mutableStateOf(targetNodes) }
  val latestLevelsRef = remember { arrayOf(targetLevels) }
  val latestNodesRef = remember { arrayOf(targetNodes) }

  LaunchedEffect(morphGeneration, targetBands, enabled, immediate) {
    if (immediate || !enabled) {
      fromLevels = targetLevels
      toLevels = targetLevels
      fromNodes = targetNodes
      toNodes = targetNodes
      lastGen = morphGeneration
      progress.snapTo(1f)
      return@LaunchedEffect
    }
    if (morphGeneration != lastGen) {
      fromLevels = latestLevelsRef[0].copyOf()
      fromNodes = latestNodesRef[0]
      toLevels = targetLevels
      toNodes = targetNodes
      lastGen = morphGeneration
      progress.snapTo(0f)
      progress.animateTo(1f, AppMotion.spatial())
    } else {
      // Direct band edit (slider/canvas drag) without a discrete take/preset switch: track live.
      fromLevels = targetLevels
      toLevels = targetLevels
      fromNodes = targetNodes
      toNodes = targetNodes
      progress.snapTo(1f)
    }
  }

  val pendingMorph = enabled && !immediate && morphGeneration != lastGen
  val animating = enabled && !immediate && (pendingMorph || progress.isRunning)
  val u = progress.value
  val displayLevels =
    when {
      pendingMorph -> latestLevelsRef[0]
      animating -> interpolateLevels(fromLevels, toLevels, u)
      else -> targetLevels
    }
  val displayNodes =
    when {
      pendingMorph -> latestNodesRef[0]
      animating -> interpolateNodes(fromNodes, toNodes, u)
      else -> targetNodes
    }

  SideEffect {
    latestLevelsRef[0] = displayLevels
    latestNodesRef[0] = displayNodes
  }

  return MorphedCurveResult(
    levels = displayLevels,
    bandPositions = displayNodes,
    morphProgress = if (animating) u.coerceIn(0f, 1f) else 1f,
  )
}

private fun List<EqBand>.toMorphedNodes(): List<MorphedBandNode> =
  mapIndexed { idx, band ->
    MorphedBandNode(
      index = idx,
      freq = band.freq.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ),
      gain = if (band.type.usesGain) band.gain else 0.0,
      enabled = band.enabled,
      alpha = 1f,
    )
  }

private fun interpolateLevels(from: DoubleArray, to: DoubleArray, u: Float): DoubleArray {
  if (from.size != to.size) return to
  val t = u.toDouble()
  return DoubleArray(to.size) { i -> from[i] + (to[i] - from[i]) * t }
}

private fun interpolateNodes(
  from: List<MorphedBandNode>,
  to: List<MorphedBandNode>,
  u: Float,
): List<MorphedBandNode> {
  if (from.isEmpty()) return to
  val t = u.toDouble()
  val clampedU = u.coerceIn(0f, 1f)
  return to.map { target ->
    val start =
      if (from.size == to.size) {
        from[target.index]
      } else {
        val targetLn = ln(target.freq)
        from.minBy { abs(ln(it.freq) - targetLn) }
      }
    val logStart = ln(start.freq.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ))
    val logEnd = ln(target.freq.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ))
    val freq = exp(logStart + (logEnd - logStart) * t).coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ)
    val gain = start.gain + (target.gain - start.gain) * t
    val alpha = if (target.index < from.size) 1f else 0.25f + 0.75f * clampedU
    MorphedBandNode(
      index = target.index,
      freq = freq,
      gain = gain,
      enabled = target.enabled,
      alpha = alpha,
    )
  }
}

/** Prompts for a profile name before saving to the encrypted Library. */
@Composable
fun SaveProfileNameDialog(
  initialName: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var draftName by remember(initialName) { mutableStateOf(initialName) }
  EnergyDialog(
    onDismissRequest = onDismiss,
    title = { Text("Save EQ Profile") },
    text = {
      EnergyTextField(
        value = draftName,
        onValueChange = { draftName = it },
        label = "Profile name",
        singleLine = true,
      )
    },
    confirmButton = {
      EnergyButton(
        onClick = { onConfirm(draftName) },
        enabled = draftName.isNotBlank(),
      ) { Text("Save") }
    },
    dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Preview(name = "Preset Fly Chip Light")
@Composable
private fun SavedPresetCurveChipLightPreview() =
  OpenEqPreview(dark = false) {
    val preset = OfflineTasteEngine.generate("more bass, less details").presets[1]
    SavedPresetCurveChip(name = preset.title, bands = preset.bands, modifier = Modifier.padding(12.dp))
  }

@Preview(name = "Preset Fly Chip Dark")
@Composable
private fun SavedPresetCurveChipDarkPreview() =
  OpenEqPreview(dark = true) {
    val preset = OfflineTasteEngine.generate("more bass, less details").presets[1]
    SavedPresetCurveChip(name = preset.title, bands = preset.bands, modifier = Modifier.padding(12.dp))
  }
