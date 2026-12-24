package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.audio.AudioDemoState
import io.github.raghavsatyadev.openeq.audio.AudioSource
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Compact Audio Demo bar: Pink Noise, Sine Tone, Log Sweep, or local WAV with live A/B EQ bypass. */
@OptIn(ExperimentalLayoutApi::class)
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

  Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(OpenEqIcons.GraphicEq, contentDescription = null, tint = scheme.primary)
          Column(Modifier.weight(1f)) {
            Text(
              text = "Audio Demo A/B",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("EQ", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
          Switch(checked = audioState.eqEnabled, onCheckedChange = onEqEnabledChange)
          if (playing != null) {
            IconButton(onClick = onStop) { Icon(OpenEqIcons.Stop, contentDescription = "Stop demo") }
          }
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = playing is AudioSource.PinkNoise, onClick = onTogglePink, label = { Text("Pink Noise") })
        FilterChip(selected = playing is AudioSource.Tone, onClick = onToggleTone, label = { Text("Tone ${toneHz.toInt()} Hz") })
        FilterChip(selected = playing is AudioSource.Sweep, onClick = onToggleSweep, label = { Text("20–20k Sweep") })
        if (trackName != null) {
          FilterChip(selected = playing is AudioSource.Track, onClick = onToggleTrack, label = { Text(trackName.take(16)) })
        }
        if (canPickWav) {
          AssistChip(
            onClick = onPickWav,
            leadingIcon = { Icon(OpenEqIcons.AudioFile, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            label = { Text("Load WAV", maxLines = 1, softWrap = false) },
          )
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

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(OpenEqIcons.VolumeUp, contentDescription = "Demo volume", tint = scheme.onSurfaceVariant)
        Slider(
          value = audioState.volume.toFloat().coerceIn(0f, 1f),
          onValueChange = { onVolumeChange(it.toDouble()) },
          valueRange = 0f..1f,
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
