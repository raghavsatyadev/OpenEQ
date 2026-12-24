package io.github.raghavsatyadev.openeq.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.theme.ui.filterChipEdge
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.dsp.roundTo
import io.github.raghavsatyadev.openeq.ui.studio.LabeledSlider

/** Hardware-level DAC/amp toggles and sliders reported by the linked device. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HardwareControlsCard(
  session: ConnectedDeviceSession,
  onUpdateExtra: (ExtraChange) -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val support = session.extrasSupport
  val state = session.extras
  Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("DAC Hardware Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      if (state.batteryPct != null) {
        Text("Battery: ${state.batteryPct}%", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
      }
      if (support.eqEnabled) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Hardware EQ Enabled", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.eqEnabled ?: true, onCheckedChange = { onUpdateExtra(ExtraChange.EqEnabled(it)) })
        }
      }
      if (support.gainMode) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("High Gain Mode", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.gainMode ?: false, onCheckedChange = { onUpdateExtra(ExtraChange.GainMode(it)) })
        }
      }
      if (support.denoise) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Microphone Denoise", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.denoise ?: false, onCheckedChange = { onUpdateExtra(ExtraChange.Denoise(it)) })
        }
      }
      if (support.dacFilters.isNotEmpty()) {
        Text("DAC Reconstruction Filter", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          support.dacFilters.forEachIndexed { idx, name ->
            val selected = state.dacFilter == idx
            FilterChip(
              selected = selected,
              onClick = { onUpdateExtra(ExtraChange.DacFilter(idx)) },
              border = filterChipEdge(selected),
              label = { Text(name) },
            )
          }
        }
      }
      if (support.dacModes.isNotEmpty()) {
        Text("Amp / DAC Mode", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          support.dacModes.forEach { m ->
            val selected = state.dacMode == m.id
            FilterChip(
              selected = selected,
              onClick = { onUpdateExtra(ExtraChange.DacMode(m.id)) },
              border = filterChipEdge(selected),
              label = { Text(m.name) },
            )
          }
        }
      }
      if (support.balance) {
        LabeledSlider(
          label = "Channel Balance",
          valueText = "${state.balance ?: 0}",
          value = (state.balance ?: 0).toFloat(),
          range = -20f..20f,
          onChange = { onUpdateExtra(ExtraChange.Balance(it.toInt())) },
        )
      }
      if (support.micGain) {
        val r = support.micGainRange
        LabeledSlider(
          label = "Mic Gain",
          valueText = "${roundTo(state.micGain ?: 0.0, 1)} dB",
          value = (state.micGain ?: 0.0).toFloat(),
          range = r.start.toFloat()..r.endInclusive.toFloat(),
          onChange = { onUpdateExtra(ExtraChange.MicGain(roundTo(it.toDouble(), 1))) },
        )
      }
    }
  }
}
