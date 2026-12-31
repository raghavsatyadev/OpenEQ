package io.github.raghavsatyadev.openeq.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.openeq.data.IemEntry
import io.github.raghavsatyadev.openeq.data.LibraryCurve
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.ui.IemDownload
import io.github.raghavsatyadev.openeq.ui.IemPickerReason
import io.github.raghavsatyadev.openeq.ui.IemPickerRequest
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Asks which IEM is plugged into the DAC, so AutoEQ corrects the right frequency response. */
@Composable
fun IemPickerDialog(
  request: IemPickerRequest,
  curves: List<LibraryCurve>,
  database: List<IemEntry>,
  download: IemDownload?,
  current: FrCurve?,
  onSelect: (FrCurve) -> Unit,
  onDownload: (IemEntry) -> Unit,
  onImport: () -> Unit,
  onNotListed: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  var query by remember { mutableStateOf("") }
  // The shipped sample shapes are not real IEMs, so they stay in the library only.
  val saved =
    remember(curves, query) {
      curves.filter { it.id != null && !it.curve.isTarget && it.curve.displayName.contains(query.trim(), ignoreCase = true) }
    }
  val found =
    remember(curves, database, query) {
      val owned = curves.mapTo(mutableSetOf()) { it.curve.displayName }
      val words = IemEntry.words(query)
      database.filter { it.curveName !in owned && it.matches(words) }
    }
  val modelCount = remember(database) { database.distinctBy { it.name }.size }

  EnergyDialog(
    onDismissRequest = onDismiss,
    title = { Text(request.deviceName?.let { "Which IEM is plugged into $it?" } ?: "Which IEM are you using?") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (request.reason == IemPickerReason.BeforeAutoEq) {
              "AutoEQ flattens the response of one specific IEM, so it needs that IEM's measurement."
            } else {
              "OpenEQ uses it for the graph, AI presets and AutoEQ, and remembers it for this DAC."
                .let { if (request.deviceName == null) it.replace(", and remembers it for this DAC", "") else it }
            },
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
        )
        EnergyTextField(
          value = query,
          onValueChange = { query = it },
          modifier = Modifier.fillMaxWidth(),
          label = if (modelCount == 0) "Search IEMs" else "Search $modelCount IEMs",
          singleLine = true,
        )
        if (download?.failed == true) {
          Text(
            text = "Could not download ${download.entry.name}. Check your internet connection and tap it again.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
          )
        }
        LazyColumn(
          modifier = Modifier.weight(1f, fill = false).heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(saved, key = { "saved ${it.id}" }) { entry ->
            IemRow(entry.curve.displayName, "In your library", selected = entry.curve.displayName == current?.displayName) {
              onSelect(entry.curve)
            }
          }
          items(found, key = { it.curveName }) { entry ->
            val loading = download?.entry == entry && !download.failed
            IemRow(entry.name, if (loading) "Downloading…" else "Measured by ${entry.credit}", loading = loading) {
              if (!loading) onDownload(entry)
            }
          }
          if (saved.isEmpty() && found.isEmpty() && query.isNotBlank()) {
            item { Text("No match. Import a measurement of your IEM.", style = MaterialTheme.typography.bodySmall) }
          }
        }
        EnergySecondaryButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
          Icon(OpenEqIcons.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Import measurement", maxLines = 1, softWrap = false)
        }
      }
    },
    confirmButton = { EnergyGhostButton(onClick = onNotListed) { Text("Mine isn't listed") } },
    dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Not now") } },
  )
}

@Composable
private fun IemRow(
  title: String,
  note: String,
  selected: Boolean = false,
  loading: Boolean = false,
  onClick: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val appHue = LocalAppEnergyHue.current
  val shape = RoundedCornerShape(16.dp)
  GlassPanel(
    modifier = Modifier.fillMaxWidth(),
    shape = shape,
    color = if (selected) scheme.surfaceContainer else scheme.surfaceContainerHigh,
    hue = if (selected) appHue else null,
    glow = { if (selected) 0.7f else 0f },
    onClick = onClick,
  ) {
    Row(
      Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          text = note,
          style = MaterialTheme.typography.bodySmall,
          color = scheme.onSurfaceVariant,
        )
      }
      if (selected) Icon(OpenEqIcons.CheckCircle, contentDescription = "Current", tint = scheme.primary)
      if (loading) EnergyOpenRing(size = 20.dp, strokeWidth = 2.dp)
    }
  }
}

/** "Your IEM" summary row shown in Studio and on the linked DAC card; wraps long IEM + rig names instead of truncating. */
@Composable
fun CurrentIemRow(
  iem: FrCurve?,
  onChange: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f)) {
        Text("Your IEM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
          text = iem?.displayName ?: "Not chosen yet",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }
      EnergyGhostButton(onClick = onChange) {
        Text(if (iem == null) "Choose IEM" else "Change IEM", maxLines = 1, softWrap = false)
      }
    }
  }
}

@Preview(name = "IEM Picker Light", widthDp = 412, heightDp = 840)
@Composable
private fun IemPickerLightPreview() = PickerPreview(dark = false, IemPickerReason.DeviceLinked, failed = false)

@Preview(name = "IEM Picker Dark", widthDp = 412, heightDp = 840)
@Composable
private fun IemPickerDarkPreview() = PickerPreview(dark = true, IemPickerReason.BeforeAutoEq, failed = true)

@Composable
private fun PickerPreview(
  dark: Boolean,
  reason: IemPickerReason,
  failed: Boolean,
) = OpenEqPreview(dark = dark) {
  val database =
    listOf(
      IemEntry("Moondrop Blessing 2", "oratory1990", "oratory1990/in-ear"),
      IemEntry("Moondrop Blessing 2 Dusk", "Super Review", "Super Review/in-ear"),
      IemEntry("Truthear Zero", "HypetheSonics on GRAS RA0045", "HypetheSonics/GRAS RA0045 in-ear"),
    )
  IemPickerDialog(
    request = IemPickerRequest(reason, "CrinEar Protocol Max"),
    curves = listOf(LibraryCurve(1, StarterLibrary.iems[1])),
    database = database,
    download = IemDownload(database[1], failed),
    current = StarterLibrary.iems[1],
    onSelect = {},
    onDownload = {},
    onImport = {},
    onNotListed = {},
    onDismiss = {},
  )
}
