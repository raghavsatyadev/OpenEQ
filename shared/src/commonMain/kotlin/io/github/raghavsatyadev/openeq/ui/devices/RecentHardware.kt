package io.github.raghavsatyadev.openeq.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.openeq.data.DeviceHistoryEntity
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.segmentedItemShape

/** The last few linked devices, newest first, on the Devices screen. */
@Composable
internal fun RecentHardware(history: List<DeviceHistoryEntity>) {
  val scheme = MaterialTheme.colorScheme
  val shown = history.take(6)
  EnergySectionHeader(title = "Recent Hardware", hue = EnergyHue.Emerald)
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    shown.forEachIndexed { idx, h ->
      GlassPanel(shape = segmentedItemShape(idx, shown.size)) {
        Row(
          Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(OpenEqIcons.History, contentDescription = null, tint = scheme.onSurfaceVariant)
          Column(Modifier.weight(1f)) {
            Text(h.name, style = MaterialTheme.typography.titleSmall)
            Text(h.details(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

/** "FiiO · USB", or just "Bluetooth" when the device names no maker. */
private fun DeviceHistoryEntity.details(): String {
  val connection = ConnectionType.entries.firstOrNull { it.name == connectionType }?.label
  return listOfNotNull(manufacturer.ifBlank { null }, connection).joinToString(" · ")
}
