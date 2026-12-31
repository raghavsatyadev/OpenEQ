package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySlider
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.EnergyVoiceEqualizer
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.openeq.audio.AudioDemoState
import io.github.raghavsatyadev.openeq.audio.AudioSource
import io.github.raghavsatyadev.openeq.ui.components.ActionPill
import io.github.raghavsatyadev.openeq.ui.components.ChoicePill
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Compact Borealis Audio Demo bar: Pink Noise, Sine Tone, Log Sweep, or local WAV with live A/B EQ bypass. */
@Composable
fun AudioDemoCard(
  audioState: AudioDemoState,
  toneHz: Double,
  trackName: String?,
  canPickWav: Boolean,
  onTogglePink: () -> Unit,
  onToggleTone: () -> Unit,
  onToggleSweep: () -> Unit,
  onToggleTrack: () -> Unit,
  onPickWav: () -> Unit,
  onToneHzChange: (Double) -> Unit,
  onEqEnabledChange: (Boolean) -> Unit,
  onVolumeChange: (Double) -> Unit,
  onStop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val playing = audioState.playing
  val appHue = LocalAppEnergyHue.current

  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    hue = if (audioState.clipping) EnergyHue.Coral else if (playing != null) appHue else null,
    glow = { if (playing != null || audioState.clipping) 0.72f else 0f },
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(OpenEqIcons.GraphicEq, contentDescription = null, tint = scheme.primary)
          Column(Modifier.weight(1f)) {
            Text(
              text = "Audio Demo A/B",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            val status =
              when {
                audioState.clipping -> "Clipping detected — lower preamp"
                audioState.error != null -> audioState.error
                playing != null -> audioState.freq?.let { "${it.toInt()} Hz live" } ?: "Auditioning live"
                else -> "Safe -18 dBFS · Soft limiter"
              }
            Text(
              text = status,
              style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
              color = if (audioState.clipping || audioState.error != null) scheme.error else scheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("EQ", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
          EnergySwitch(checked = audioState.eqEnabled, onCheckedChange = onEqEnabledChange)
          if (playing != null) {
            EnergyIconButton(onClick = onStop) { Icon(OpenEqIcons.Stop, contentDescription = "Stop demo") }
          }
        }
      }

      if (playing != null) {
        EnergyVoiceEqualizer(
          active = true,
          bars = 21,
          amplitude = audioState.volume.toFloat().coerceIn(0.25f, 1f),
          hue = if (audioState.eqEnabled) appHue else EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth().height(28.dp),
        )
      }

      BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scrollFallback = (maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)) < 275.dp
        val rowMod =
          if (scrollFallback) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
          else Modifier.fillMaxWidth()
        val trackLabel = trackName?.substringBeforeLast('.')?.ifBlank { "WAV" }
        Row(
          modifier = rowMod,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val itemMod = if (scrollFallback) Modifier else Modifier.weight(1f)
          ChoicePill(
            label = "Pink",
            selected = playing is AudioSource.PinkNoise,
            onClick = onTogglePink,
            modifier = itemMod,
            semanticsRole = Role.Checkbox,
          )
          ChoicePill(
            label = "Tone",
            selected = playing is AudioSource.Tone,
            onClick = onToggleTone,
            modifier = itemMod,
            semanticsRole = Role.Checkbox,
          )
          ChoicePill(
            label = "Sweep",
            selected = playing is AudioSource.Sweep,
            onClick = onToggleSweep,
            modifier = itemMod,
            semanticsRole = Role.Checkbox,
          )
          if (trackLabel != null) {
            ChoicePill(
              label = trackLabel,
              selected = playing is AudioSource.Track,
              onClick = onToggleTrack,
              modifier = itemMod,
              semanticsRole = Role.Checkbox,
            )
            if (canPickWav) {
              EnergyIconButton(onClick = onPickWav) {
                Icon(
                  imageVector = OpenEqIcons.AudioFile,
                  contentDescription = "Change WAV file",
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          } else if (canPickWav) {
            ActionPill(
              label = "WAV",
              onClick = onPickWav,
              modifier = itemMod,
              leadingIcon = OpenEqIcons.AudioFile,
            )
          }
        }
      }

      if (playing is AudioSource.Tone) {
        LabeledSlider(
          label = "Tone Frequency",
          valueText = "${toneHz.toInt()} Hz",
          value = toneHz.toFloat().coerceIn(20f, 16_000f),
          range = 20f..16_000f,
          onChange = { onToneHzChange(it.toDouble()) },
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(OpenEqIcons.VolumeUp, contentDescription = "Demo volume", tint = scheme.onSurfaceVariant)
        EnergySlider(
          value = audioState.volume.toFloat().coerceIn(0f, 1f),
          onValueChange = { onVolumeChange(it.toDouble()) },
          valueRange = 0f..1f,
          height = 40.dp,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "${(audioState.volume * 100).toInt()}%",
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
      }
    }
  }
}

@Preview(name = "Audio Demo Light", widthDp = 412)
@Composable
private fun AudioDemoPreview() =
  OpenEqPreview(dark = false) {
    AudioDemoCard(
      audioState = AudioDemoState(playing = AudioSource.PinkNoise, eqEnabled = true, volume = 0.35),
      toneHz = 1000.0,
      trackName = null,
      canPickWav = true,
      onTogglePink = {},
      onToggleTone = {},
      onToggleSweep = {},
      onToggleTrack = {},
      onPickWav = {},
      onToneHzChange = {},
      onEqEnabledChange = {},
      onVolumeChange = {},
      onStop = {},
    )
  }
