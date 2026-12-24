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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.data.LibraryCurve
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.ui.IemPickerReason
import io.github.raghavsatyadev.openeq.ui.IemPickerRequest
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Asks which IEM is plugged into the DAC, so AutoEQ corrects the right frequency response. */
@Composable
fun IemPickerDialog(
  request: IemPickerRequest,
  curves: List<LibraryCurve>,
  current: FrCurve?,
  onSelect: (FrCurve) -> Unit,
  onImport: () -> Unit,
  onNotListed: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  var query by remember { mutableStateOf("") }
  val matches =
    remember(curves, query) {
      curves
        .filter { !it.curve.isTarget && it.curve.displayName.contains(query.trim(), ignoreCase = true) }
        .sortedBy { it.id == null }
    }

  AlertDialog(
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
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Search your curves") },
          singleLine = true,
        )
        LazyColumn(Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          items(matches) { entry -> IemRow(entry, entry.curve.displayName == current?.displayName) { onSelect(entry.curve) } }
          if (matches.isEmpty()) {
            item { Text("No match. Import a measurement of your IEM.", style = MaterialTheme.typography.bodySmall) }
          }
        }
        FilledTonalButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
          Icon(OpenEqIcons.FileOpen, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Import measurement", maxLines = 1, softWrap = false)
        }
      }
    },
    confirmButton = { TextButton(onClick = onNotListed) { Text("Mine isn't listed") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
  )
}

@Composable
private fun IemRow(
  entry: LibraryCurve,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  Surface(
    modifier = Modifier.fillMaxWidth().clip(shape).clickable(role = Role.Button, onClick = onClick),
    shape = shape,
    color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest,
  ) {
    Row(
      Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f)) {
        Text(entry.curve.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          text = if (entry.id == null) "Sample shape, not a real IEM" else "Imported measurement",
          style = MaterialTheme.typography.bodySmall,
          color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
      }
      if (selected) Icon(OpenEqIcons.CheckCircle, contentDescription = "Current", tint = scheme.primary)
    }
  }
}

/** One-line "IEM: … · Change" row shown in the studio and on the linked DAC. */
@Composable
fun CurrentIemRow(
  iem: FrCurve?,
  onChange: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text("Your IEM", style = MaterialTheme.typography.labelMedium)
      Text(
        text = iem?.displayName ?: "Not chosen yet",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    TextButton(onClick = onChange) { Text(if (iem == null) "Choose IEM" else "Change IEM") }
  }
}

@Preview(name = "IEM Picker Light", widthDp = 412, heightDp = 840)
@Composable
private fun IemPickerLightPreview() = PickerPreview(dark = false, IemPickerReason.DeviceLinked)

@Preview(name = "IEM Picker Dark", widthDp = 412, heightDp = 840)
@Composable
private fun IemPickerDarkPreview() = PickerPreview(dark = true, IemPickerReason.BeforeAutoEq)

@Composable
private fun PickerPreview(
  dark: Boolean,
  reason: IemPickerReason,
) = OpenEqPreview(dark = dark) {
  IemPickerDialog(
    request = IemPickerRequest(reason, "CrinEar Protocol Max"),
    curves = StarterLibrary.all.map { LibraryCurve(null, it) },
    current = StarterLibrary.iems[1],
    onSelect = {},
    onImport = {},
    onNotListed = {},
    onDismiss = {},
  )
}
