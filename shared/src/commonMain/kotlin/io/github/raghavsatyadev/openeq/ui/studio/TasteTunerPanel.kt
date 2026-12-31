package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyCometPill
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.FourPointSparkIcon
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora
import io.github.raghavsatyadev.appkit.energy.filamentPill
import io.github.raghavsatyadev.appkit.energy.isDarkEnergy
import io.github.raghavsatyadev.appkit.energy.rememberEnergyTime
import io.github.raghavsatyadev.appkit.motion.AppMotion
import io.github.raghavsatyadev.appkit.motion.LocalFlyToTargetState
import io.github.raghavsatyadev.appkit.motion.animationsEnabled
import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.openeq.ai.OfflineTasteEngine
import io.github.raghavsatyadev.openeq.ai.OnDeviceAiStatus
import io.github.raghavsatyadev.openeq.ai.TastePreset
import io.github.raghavsatyadev.openeq.dsp.formatPrecise
import io.github.raghavsatyadev.openeq.ui.components.ChoicePillGrid
import io.github.raghavsatyadev.openeq.ui.components.OpenEqFlyKeys
import io.github.raghavsatyadev.openeq.ui.components.ResponseMiniChart
import io.github.raghavsatyadev.openeq.ui.components.TasteCurveGhostToken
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
 * and deterministic offline perceptual compilation. Houses OpenEQ's single four-colour filament pill.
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
  val dark = isDarkEnergy
  val aiHue = EnergyHue.Cobalt
  val statusHint =
    when (onDeviceStatus) {
      OnDeviceAiStatus.Ready -> "On-device Gemini Nano ready"
      OnDeviceAiStatus.Downloadable -> "Gemini Nano downloadable via AICore"
      is OnDeviceAiStatus.Unavailable -> engineLabel ?: "Offline Acoustic Engine ready"
    }
  val aiTime = rememberEnergyTime(busy)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    GlassPanel(
      shape = RoundedCornerShape(24.dp),
      hue = aiHue,
      glow = { if (busy) 1f else 0.72f },
    ) {
      Column(
        Modifier
          .fillMaxWidth()
          .aurora(hue = { aiHue }, shape = AuroraShape.HORIZON, time = aiTime, gain = { if (busy) 0.75f else 0.42f })
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FourPointSparkIcon(size = 16.dp, spectral = true, spinDegPerSec = if (busy) 54f else 0f)
              Text("AI Taste Tuner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text(statusHint, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
          EnergyChip(onClick = onOpenAiSettings, selected = false) {
            Text("Engine", style = MaterialTheme.typography.labelMedium)
          }
        }

        // OpenEQ's single four-colour AI filament prompt pill
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .filamentPill(continuous = true)
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FourPointSparkIcon(size = 18.dp, spectral = true, spinDegPerSec = if (busy) 72f else 0f)
          Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (prompt.isEmpty()) {
              Text(
                text = "e.g. more sub-bass, warmer vocals, less harsh treble",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 2,
              )
            }
            BasicTextField(
              value = prompt,
              onValueChange = onPromptChange,
              modifier = Modifier.fillMaxWidth(),
              maxLines = 2,
              textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
              cursorBrush = SolidColor(if (dark) aiHue.darkInk else aiHue.ink),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
              keyboardActions = KeyboardActions(onSend = { if (!busy) onGenerate(null) }),
            )
          }
        }

        ChoicePillGrid(
          items = QUICK_TASTES,
          columns = 3,
          selected = { prompt.trim().equals(it.prompt, ignoreCase = true) },
          label = { it.label },
          onSelect = { onGenerate(it.prompt) },
          semanticsRole = Role.Button,
        )

        if (busy) {
          Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            EnergyCometPill(text = "Shaping 3 safe presets…", active = true, hue = aiHue)
          }
        }

        EnergyButton(
          onClick = { onGenerate(null) },
          enabled = !busy,
          hue = aiHue,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(OpenEqIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(if (busy) "Shaping 3 presets…" else "Generate 3 Safe Presets", maxLines = 1, softWrap = false)
        }

        if (!note.isNullOrBlank()) {
          Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
      }
    }

    if (presets.isNotEmpty()) {
      EnergySectionHeader(
        title = "Tap any take to audition live",
        hue = aiHue,
        trailing =
          if (!engineLabel.isNullOrBlank()) {
            { EnergyBadge(hue = aiHue) { Text(engineLabel, maxLines = 1) } }
          } else null,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { preset ->
          TasteTakeCard(
            preset = preset,
            active = preset.id == activePresetId,
            isDeviceLinked = isDeviceLinked,
            isDeviceBusy = isDeviceBusy,
            onSelect = { onSelectPreset(preset) },
            onSavePreset = onSavePreset,
            onPushPreset = onPushPreset,
          )
        }
      }
    }
  }
}

@Composable
private fun TasteTakeCard(
  preset: TastePreset,
  active: Boolean,
  isDeviceLinked: Boolean,
  isDeviceBusy: Boolean,
  onSelect: () -> Unit,
  onSavePreset: () -> Unit,
  onPushPreset: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val dark = isDarkEnergy
  val density = LocalDensity.current
  val motionEnabled = animationsEnabled()
  val flyState = LocalFlyToTargetState.current
  val sourceKey = OpenEqFlyKeys.tasteTakeCurve(preset.id)
  val accentHue = EnergyHue.Aqua

  GlassPanel(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = if (active) scheme.surfaceContainer else scheme.surfaceContainerLow,
    hue = if (active) accentHue else null,
    glow = { if (active) 0.85f else 0f },
    onClick = {
      if (!active && flyState != null) {
        val targetBounds = flyState.targetBounds(OpenEqFlyKeys.BigGraph)
        if (targetBounds != null && targetBounds.height >= with(density) { 72.dp.toPx() } && targetBounds.top >= 0f) {
          flyState.launch(
            sourceKey = sourceKey,
            targetKey = OpenEqFlyKeys.BigGraph,
            arcHeightFraction = 0.14f,
            maxDurationMillis = 300,
          ) {
            TasteCurveGhostToken(bands = preset.bands, lineColor = scheme.primary)
          }
        }
      }
      onSelect()
    },
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AnimatedVisibility(
            visible = active,
            enter = fadeIn(AppMotion.effectsOrSnap(motionEnabled)),
            exit = fadeOut(AppMotion.effectsOrSnap(motionEnabled)),
          ) {
            Icon(
              OpenEqIcons.CheckCircle,
              contentDescription = "Active",
              tint = if (dark) accentHue.darkInk else accentHue.ink,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = "${preset.tierLabel} · ${preset.title}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
          )
        }
        EnergyBadge(hue = if (active) accentHue else null) {
          Text(
            text = "${preset.bands.size}b · ${formatPrecise(preset.preamp)} dB",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
          )
        }
      }
      Text(
        text = preset.summary,
        style = MaterialTheme.typography.bodySmall,
        color = scheme.onSurfaceVariant,
      )
      ResponseMiniChart(
        bands = preset.bands,
        modifier = Modifier.flySource(sourceKey),
        labelColor = scheme.onSurfaceVariant,
      )
      if (preset.safety.hasWarnings) {
        Text(
          text = "Safety note: ${preset.safety.findings.first().title}",
          style = MaterialTheme.typography.labelSmall,
          color = if (dark) EnergyHue.Coral.darkInk else EnergyHue.Coral.ink,
        )
      }
      AnimatedVisibility(
        visible = active,
        enter = fadeIn(AppMotion.effectsOrSnap(motionEnabled)) + expandVertically(AppMotion.spatialOrSnap(motionEnabled)),
        exit = fadeOut(AppMotion.effectsOrSnap(motionEnabled)) + shrinkVertically(AppMotion.spatialOrSnap(motionEnabled)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          EnergySecondaryButton(
            onClick = onSavePreset,
            modifier = (if (isDeviceLinked) Modifier.weight(1f) else Modifier).flySource(OpenEqFlyKeys.TasteSaveAction),
          ) {
            Icon(OpenEqIcons.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save", maxLines = 1, softWrap = false)
          }
          if (isDeviceLinked) {
            EnergyButton(
              onClick = onPushPreset,
              enabled = !isDeviceBusy,
              modifier = Modifier.weight(1f),
            ) {
              Icon(OpenEqIcons.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Push to DAC", maxLines = 1, softWrap = false)
            }
          }
        }
      }
    }
  }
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
