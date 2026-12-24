package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import io.github.raghavsatyadev.openeq.ai.OfflineTasteEngine
import io.github.raghavsatyadev.openeq.ai.OnDeviceAiStatus
import io.github.raghavsatyadev.openeq.ai.TastePreset
import io.github.raghavsatyadev.openeq.dsp.formatPrecise
import io.github.raghavsatyadev.openeq.ui.components.ChoicePillGrid
import io.github.raghavsatyadev.openeq.ui.components.ResponseMiniChart
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

private data class QuickTaste(val label: String, val prompt: String)

private val QUICK_TASTES =
  listOf(
    QuickTaste("Warm bass", "More bass, less sharp details"),
    QuickTaste("Bass & crisp", "More bass and crisp details"),
    QuickTaste("Warm vocals", "Warmer vocals, tame sibilance"),
    QuickTaste("Smooth highs", "Relaxed smooth listening"),
    QuickTaste("Punchy V", "Punchy V-shape fun"),
    QuickTaste("Gaming cues", "Gaming footsteps clarity"),
  )

/**
 * Natural-language AI Taste Tuner backed by Android AICore (Gemini Nano), optional BYOK/Ollama,
 * and deterministic offline perceptual compilation. Always yields 3 safe, auditionable presets.
 */
@Composable
fun TasteTunerPanel(
  prompt: String,
  busy: Boolean,
  presets: List<TastePreset>,
  activePresetId: String?,
  engineLabel: String?,
  note: String?,
  onDeviceStatus: OnDeviceAiStatus,
  isDeviceLinked: Boolean,
  isDeviceBusy: Boolean = false,
  onPromptChange: (String) -> Unit,
  onGenerate: (String?) -> Unit,
  onSelectPreset: (TastePreset) -> Unit,
  onSavePreset: () -> Unit,
  onPushPreset: () -> Unit,
  onOpenAiSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val statusHint =
    when (onDeviceStatus) {
      OnDeviceAiStatus.Ready -> "On-device Gemini Nano ready"
      OnDeviceAiStatus.Downloadable -> "Gemini Nano downloadable via AICore"
      is OnDeviceAiStatus.Unavailable -> engineLabel ?: "Offline Acoustic Engine ready"
    }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f)) {
            Text("AI Taste Tuner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(statusHint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
          AssistChip(onClick = onOpenAiSettings, label = { Text("Engine") })
        }

        OutlinedTextField(
          value = prompt,
          onValueChange = onPromptChange,
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Describe the sound you want") },
          placeholder = { Text("e.g. more sub-bass, warmer vocals, less harsh treble") },
          maxLines = 2,
          shape = RoundedCornerShape(16.dp),
        )

        ChoicePillGrid(
          items = QUICK_TASTES,
          columns = 3,
          selected = { prompt.trim().equals(it.prompt, ignoreCase = true) },
          label = { it.label },
          onSelect = { onGenerate(it.prompt) },
          semanticsRole = Role.Button,
        )

        if (busy) {
          LuminousGenerationBar()
        }

        Button(
          onClick = { onGenerate(null) },
          enabled = !busy,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(OpenEqIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text(if (busy) "Shaping 3 presets…" else "Generate 3 Safe Presets", maxLines = 1, softWrap = false)
        }

        if (!note.isNullOrBlank()) {
          Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
      }
    }

    if (presets.isNotEmpty()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Tap any take to audition live",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        if (!engineLabel.isNullOrBlank()) {
          Text(engineLabel, style = MaterialTheme.typography.labelSmall, color = scheme.primary)
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { preset ->
          val active = preset.id == activePresetId
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onSelectPreset(preset) },
            shape = RoundedCornerShape(20.dp),
            color = if (active) scheme.primaryContainer else scheme.surfaceContainerLow,
            border = if (active) BorderStroke(1.5.dp, scheme.primary) else null,
          ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (active) {
                    Icon(OpenEqIcons.CheckCircle, contentDescription = "Active", tint = scheme.primary, modifier = Modifier.size(18.dp))
                  }
                  Text(
                    text = "${preset.tierLabel} · ${preset.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
                  )
                }
                Text(
                  text = "${preset.bands.size} bands · ${formatPrecise(preset.preamp)} dB",
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
                )
              }
              Text(
                text = preset.summary,
                style = MaterialTheme.typography.bodySmall,
                color = if (active) scheme.onPrimaryContainer.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
              )
              ResponseMiniChart(
                bands = preset.bands,
                labelColor = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
              )
              if (preset.safety.hasWarnings) {
                Text(
                  text = "Safety note: ${preset.safety.findings.first().title}",
                  style = MaterialTheme.typography.labelSmall,
                  color = scheme.error,
                )
              }
              if (active) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilledTonalButton(
                    onClick = onSavePreset,
                    modifier = if (isDeviceLinked) Modifier.weight(1f) else Modifier,
                  ) {
                    Icon(OpenEqIcons.Save, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Save", maxLines = 1, softWrap = false)
                  }
                  if (isDeviceLinked) {
                    Button(
                      onClick = onPushPreset,
                      enabled = !isDeviceBusy,
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(OpenEqIcons.Upload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                      Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                      Text("Push to DAC", maxLines = 1, softWrap = false)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

/** Target-anchored copper-to-amber luminous sweep for AI generation (respects reduced motion). */
@Composable
private fun LuminousGenerationBar() {
  val scheme = MaterialTheme.colorScheme
  val animated = animationsEnabled()
  val offset =
    if (animated) {
      val transition = rememberInfiniteTransition(label = "tasteSweep")
      val v by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
          label = "sweepOffset",
        )
      v
    } else {
      0.5f
    }
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(
          Brush.horizontalGradient(
            0f to scheme.primaryContainer,
            offset.coerceIn(0.15f, 0.85f) to scheme.primary,
            1f to scheme.tertiary,
          )
        )
  )
}

@Preview(name = "Taste Tuner Light", widthDp = 412)
@Composable
private fun TasteTunerLightPreview() =
  OpenEqPreview(dark = false) {
    val sample = OfflineTasteEngine.generate("more bass, less details")
    TasteTunerPanel(
      prompt = "more bass, less details",
      busy = false,
      presets = sample.presets,
      activePresetId = sample.presets[1].id,
      engineLabel = "Gemini Nano (On-device)",
      note = null,
      onDeviceStatus = OnDeviceAiStatus.Ready,
      isDeviceLinked = true,
      onPromptChange = {},
      onGenerate = {},
      onSelectPreset = {},
      onSavePreset = {},
      onPushPreset = {},
      onOpenAiSettings = {},
    )
  }

@Preview(name = "Taste Tuner Dark", widthDp = 412)
@Composable
private fun TasteTunerDarkPreview() =
  OpenEqPreview(dark = true) {
    val sample = OfflineTasteEngine.generate("warmer vocals, tame sibilance")
    TasteTunerPanel(
      prompt = "warmer vocals, tame sibilance",
      busy = true,
      presets = sample.presets,
      activePresetId = sample.presets[0].id,
      engineLabel = "Offline Acoustic Engine",
      note = null,
      onDeviceStatus = OnDeviceAiStatus.Unavailable("Desktop"),
      isDeviceLinked = false,
      onPromptChange = {},
      onGenerate = {},
      onSelectPreset = {},
      onSavePreset = {},
      onPushPreset = {},
      onOpenAiSettings = {},
    )
  }
