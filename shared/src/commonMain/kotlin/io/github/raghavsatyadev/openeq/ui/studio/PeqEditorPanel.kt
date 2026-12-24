package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.ui.filterChipEdge
import io.github.raghavsatyadev.openeq.dsp.AutoEqConfig
import io.github.raghavsatyadev.openeq.dsp.EasyEqState
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.dsp.TargetAdjustment
import io.github.raghavsatyadev.openeq.dsp.formatFreqCompact
import io.github.raghavsatyadev.openeq.dsp.formatFreqHz
import io.github.raghavsatyadev.openeq.dsp.formatPrecise
import io.github.raghavsatyadev.openeq.dsp.formatSigned
import io.github.raghavsatyadev.openeq.dsp.roundTo
import io.github.raghavsatyadev.openeq.ui.components.ChoicePill
import io.github.raghavsatyadev.openeq.ui.defaultStarterBands
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqAccents
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import kotlin.math.ln
import kotlin.math.pow

private val EDITABLE_TYPES = listOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.NO)

/** The - and + buttons only drop floating-point noise, never decimals that were imported. */
private const val STEP_DIGITS = 4

@Composable
fun PeqEditorPanel(
  bands: List<EqBand>,
  selectedBandIndex: Int?,
  preampDb: Double,
  autoPreamp: Boolean,
  sendsPreamp: Boolean = true,
  allowedTypes: Set<FilterType>,
  minGain: Double,
  maxGain: Double,
  minQ: Double = 0.1,
  maxQ: Double = 15.0,
  onSelectBand: (Int) -> Unit,
  onUpdateBand: (Int, (EqBand) -> EqBand) -> Unit,
  onAddBand: () -> Unit,
  onRemoveBand: (Int) -> Unit,
  onAutoPreampChange: (Boolean) -> Unit,
  onPreampChange: (Double) -> Unit,
  onResetFlat: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val activeIdx = (selectedBandIndex ?: 0).coerceIn(0, (bands.lastIndex).coerceAtLeast(0))
  val band = bands.getOrNull(activeIdx)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Band selector strip
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      bands.forEachIndexed { idx, b ->
        val selected = idx == activeIdx
        val freqLabel = formatFreqCompact(b.freq)
        val gainLabel = formatSigned(b.gain)
        FilterChip(
          selected = selected,
          onClick = { onSelectBand(idx) },
          border = filterChipEdge(selected),
          label = {
            Text(
              text = "${idx + 1} · $freqLabel · $gainLabel",
              style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
              maxLines = 1,
              softWrap = false,
            )
          },
        )
      }
      FilledTonalButton(onClick = onAddBand) {
        Icon(OpenEqIcons.Add, contentDescription = "Add band", modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text("Band", maxLines = 1, softWrap = false)
      }
    }

    // Selected band controls
    if (band != null) {
      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Band ${activeIdx + 1} · ${band.type.label}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Switch(
                checked = band.enabled,
                onCheckedChange = { on -> onUpdateBand(activeIdx) { it.copy(enabled = on) } },
              )
              if (bands.size > 1) {
                IconButton(onClick = { onRemoveBand(activeIdx) }) {
                  Icon(OpenEqIcons.Delete, contentDescription = "Remove band")
                }
              }
            }
          }

          val visibleTypes = EDITABLE_TYPES.filter { it in allowedTypes || it == band.type }
          BoxWithConstraints(Modifier.fillMaxWidth()) {
            val scrollTypes =
              visibleTypes.size > 4 && (maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)) < 265.dp
            val rowMod =
              if (scrollTypes) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
              else Modifier.fillMaxWidth()
            Row(modifier = rowMod, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              visibleTypes.forEach { type ->
                ChoicePill(
                  label = type.code,
                  selected = band.type == type,
                  onClick = { onUpdateBand(activeIdx) { it.copy(type = type) } },
                  modifier = if (scrollTypes) Modifier else Modifier.weight(1f),
                )
              }
            }
          }

          LabeledSlider(
            label = "Frequency",
            valueText = "${formatFreqHz(band.freq)} Hz",
            value = freqToUnit(band.freq),
            range = 0f..1f,
            onChange = { u -> onUpdateBand(activeIdx) { it.copy(freq = roundTo(unitToFreq(u), 0)) } },
            onStepDown = {
              onUpdateBand(activeIdx) {
                val base = roundTo(it.freq, 0)
                it.copy(freq = roundTo((base - freqStep(base)).coerceIn(20.0, 20_000.0), 0))
              }
            },
            onStepUp = {
              onUpdateBand(activeIdx) {
                val base = roundTo(it.freq, 0)
                it.copy(freq = roundTo((base + freqStep(base)).coerceIn(20.0, 20_000.0), 0))
              }
            },
          )

          if (band.type.usesGain) {
            LabeledSlider(
              label = "Gain",
              valueText = "${formatSigned(band.gain)} dB",
              value = band.gain.toFloat().coerceIn(minGain.toFloat(), maxGain.toFloat()),
              range = minGain.toFloat()..maxGain.toFloat(),
              onChange = { g -> onUpdateBand(activeIdx) { it.copy(gain = roundTo(g.toDouble(), 1)) } },
              onStepDown = { onUpdateBand(activeIdx) { it.copy(gain = roundTo((it.gain - 0.1).coerceIn(minGain, maxGain), STEP_DIGITS)) } },
              onStepUp = { onUpdateBand(activeIdx) { it.copy(gain = roundTo((it.gain + 0.1).coerceIn(minGain, maxGain), STEP_DIGITS)) } },
            )
          }

          LabeledSlider(
            label = "Q Factor",
            valueText = formatPrecise(band.q),
            value = qToUnit(band.q, minQ, maxQ),
            range = 0f..1f,
            onChange = { u -> onUpdateBand(activeIdx) { it.copy(q = roundTo(unitToQ(u, minQ, maxQ), 2)) } },
            onStepDown = { onUpdateBand(activeIdx) { it.copy(q = roundTo((it.q - 0.05).coerceIn(minQ, maxQ), STEP_DIGITS)) } },
            onStepUp = { onUpdateBand(activeIdx) { it.copy(q = roundTo((it.q + 0.05).coerceIn(minQ, maxQ), STEP_DIGITS)) } },
          )
        }
      }
    }

    // Preamp & safety headroom strip
    Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("Auto-Preamp Headroom", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
              text =
                if (sendsPreamp) "Keeps peaks at or below 0 dBFS to avoid clipping"
                else "Connected hardware ignores preamp — keep boosts conservative",
              style = MaterialTheme.typography.bodySmall,
              color = if (sendsPreamp) scheme.onSurfaceVariant else scheme.error,
            )
          }
          Switch(checked = autoPreamp, onCheckedChange = onAutoPreampChange, enabled = sendsPreamp)
        }
        LabeledSlider(
          label = "Preamp",
          valueText = "${formatPrecise(preampDb)} dB",
          value = preampDb.toFloat().coerceIn(-24f, 0f),
          range = -24f..0f,
          enabled = sendsPreamp,
          onChange = { onPreampChange(roundTo(it.toDouble(), 1)) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          FilledTonalButton(onClick = onResetFlat) {
            Icon(OpenEqIcons.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Clear EQ", maxLines = 1, softWrap = false)
          }
        }
      }
    }
  }
}

@Composable
fun EasyEqPanel(
  easyEq: EasyEqState,
  onUpdate: (EasyEqState) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Easy EQ (3-Slider Tone Shaper)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(
        text = "Maps cleanly to hardware shelves or peak filters matching eq.hangout.audio.",
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
      )
      LabeledSlider(
        label = "Bass",
        valueText = "${if (easyEq.bass > 0) "+" else ""}${roundTo(easyEq.bass, 1)} dB",
        value = easyEq.bass.toFloat(),
        range = -12f..12f,
        onChange = { onUpdate(easyEq.copy(bass = roundTo(it.toDouble(), 1))) },
      )
      LabeledSlider(
        label = "Tilt",
        valueText = "${if (easyEq.tilt > 0) "+" else ""}${roundTo(easyEq.tilt, 2)} dB/oct",
        value = easyEq.tilt.toFloat(),
        range = -1.5f..1.5f,
        onChange = { onUpdate(easyEq.copy(tilt = roundTo(it.toDouble(), 2))) },
      )
      LabeledSlider(
        label = "Brightness",
        valueText = "${if (easyEq.brightness > 0) "+" else ""}${roundTo(easyEq.brightness, 1)} dB",
        value = easyEq.brightness.toFloat(),
        range = -12f..12f,
        onChange = { onUpdate(easyEq.copy(brightness = roundTo(it.toDouble(), 1))) },
      )
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        FilledTonalButton(onClick = { onUpdate(EasyEqState()) }) { Text("Zero sliders") }
      }
    }
  }
}

@Composable
fun AutoEqPanel(
  iem: FrCurve?,
  target: FrCurve,
  targetAdjustment: TargetAdjustment,
  config: AutoEqConfig,
  running: Boolean,
  summary: String?,
  onTargetAdjustment: (TargetAdjustment) -> Unit,
  onConfigChange: (AutoEqConfig) -> Unit,
  onRunAutoEq: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("AutoEQ: flatten my IEM to a target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(
        text = iem?.let { "Fit ${it.displayName} → ${target.name}" } ?: "You will be asked which IEM you use, then it is fitted to ${target.name}",
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
      )
      LabeledSlider(
        label = "Bands",
        valueText = "${config.maxBands}",
        value = config.maxBands.toFloat(),
        range = 3f..12f,
        onChange = { onConfigChange(config.copy(maxBands = it.toInt())) },
      )
      LabeledSlider(
        label = "Max Frequency",
        valueText = "${config.maxFreq.toInt()} Hz",
        value = config.maxFreq.toFloat().coerceIn(4000f, 20000f),
        range = 4000f..20000f,
        onChange = { onConfigChange(config.copy(maxFreq = roundTo(it.toDouble(), 0))) },
      )
      LabeledSlider(
        label = "Target Tilt",
        valueText = "${roundTo(targetAdjustment.tiltDbPerOctave, 2)} dB/oct",
        value = targetAdjustment.tiltDbPerOctave.toFloat(),
        range = -1.5f..1.5f,
        onChange = { onTargetAdjustment(targetAdjustment.copy(tiltDbPerOctave = roundTo(it.toDouble(), 2))) },
      )
      LabeledSlider(
        label = "Target Bass Shelf",
        valueText = "${roundTo(targetAdjustment.bassShelfDb, 1)} dB",
        value = targetAdjustment.bassShelfDb.toFloat(),
        range = -6f..8f,
        onChange = { onTargetAdjustment(targetAdjustment.copy(bassShelfDb = roundTo(it.toDouble(), 1))) },
      )
      LabeledSlider(
        label = "Target Treble Shelf",
        valueText = "${roundTo(targetAdjustment.trebleShelfDb, 1)} dB",
        value = targetAdjustment.trebleShelfDb.toFloat(),
        range = -6f..6f,
        onChange = { onTargetAdjustment(targetAdjustment.copy(trebleShelfDb = roundTo(it.toDouble(), 1))) },
      )
      LabeledSlider(
        label = "Ear Gain (2.75 kHz)",
        valueText = "${roundTo(targetAdjustment.earGainDb, 1)} dB",
        value = targetAdjustment.earGainDb.toFloat(),
        range = -5f..5f,
        onChange = { onTargetAdjustment(targetAdjustment.copy(earGainDb = roundTo(it.toDouble(), 1))) },
      )
      if (!summary.isNullOrBlank()) {
        val dark = scheme.background.luminance() < 0.5f
        val okFg = OpenEqAccents.linkedColor(dark)
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = OpenEqAccents.linkedContainer(dark),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = OpenEqIcons.CheckCircle,
              contentDescription = null,
              tint = okFg,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = summary,
              style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
              fontWeight = FontWeight.SemiBold,
              color = okFg,
            )
          }
        }
      }
      Button(onClick = onRunAutoEq, enabled = !running, modifier = Modifier.fillMaxWidth()) {
        Icon(OpenEqIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(if (running) "Solving PEQ…" else "Run AutoEQ", maxLines = 1, softWrap = false)
      }
    }
  }
}

@Composable
internal fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  enabled: Boolean = true,
  onChange: (Float) -> Unit,
  onStepDown: (() -> Unit)? = null,
  onStepUp: (() -> Unit)? = null,
) {
  val lo = if (range.start.isFinite()) range.start else 0f
  val hi = if (range.endInclusive.isFinite() && range.endInclusive > lo) range.endInclusive else lo + 1f
  val safeValue = if (value.isFinite()) value.coerceIn(lo, hi) else lo
  Column {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (onStepDown != null) {
          androidx.compose.material3.TextButton(onClick = onStepDown, enabled = enabled) { Text("−") }
        }
        Text(
          text = valueText,
          style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.SemiBold,
        )
        if (onStepUp != null) {
          androidx.compose.material3.TextButton(onClick = onStepUp, enabled = enabled) { Text("+") }
        }
      }
    }
    Slider(
      value = safeValue,
      onValueChange = onChange,
      valueRange = lo..hi,
      enabled = enabled,
    )
  }
}

private fun freqStep(hz: Double): Double = when {
  hz < 100.0 -> 1.0
  hz < 1000.0 -> 10.0
  else -> 50.0
}
private fun freqToUnit(hz: Double): Float = (ln(hz.coerceIn(20.0, 20_000.0) / 20.0) / ln(1000.0)).toFloat()
private fun unitToFreq(u: Float): Double = 20.0 * 1000.0.pow(u.coerceIn(0f, 1f).toDouble())
private fun qToUnit(q: Double, minQ: Double = 0.1, maxQ: Double = 15.0): Float {
  val lo = minQ.coerceAtLeast(0.05)
  val hi = maxQ.coerceAtLeast(lo + 0.1)
  return (ln(q.coerceIn(lo, hi) / lo) / ln(hi / lo)).toFloat()
}
private fun unitToQ(u: Float, minQ: Double = 0.1, maxQ: Double = 15.0): Double {
  val lo = minQ.coerceAtLeast(0.05)
  val hi = maxQ.coerceAtLeast(lo + 0.1)
  return lo * (hi / lo).pow(u.coerceIn(0f, 1f).toDouble())
}

@Preview(name = "PEQ Editor Light", widthDp = 412)
@Composable
private fun PeqEditorLightPreview() =
  OpenEqPreview(dark = false) {
    PeqEditorPanel(
      bands = defaultStarterBands(),
      selectedBandIndex = 0,
      preampDb = -2.0,
      autoPreamp = true,
      allowedTypes = setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ),
      minGain = -12.0,
      maxGain = 12.0,
      onSelectBand = {},
      onUpdateBand = { _, _ -> },
      onAddBand = {},
      onRemoveBand = {},
      onAutoPreampChange = {},
      onPreampChange = {},
      onResetFlat = {},
    )
  }

@Preview(name = "AutoEQ Dark", widthDp = 412)
@Composable
private fun AutoEqDarkPreview() =
  OpenEqPreview(dark = true) {
    AutoEqPanel(
      iem = StarterLibrary.iems.first(),
      target = StarterLibrary.harmanInEar,
      targetAdjustment = TargetAdjustment(),
      config = AutoEqConfig(),
      running = false,
      summary = "Matched target within 0.11 dB (was 2.09 dB off · 8 bands)",
      onTargetAdjustment = {},
      onConfigChange = {},
      onRunAutoEq = {},
    )
  }
