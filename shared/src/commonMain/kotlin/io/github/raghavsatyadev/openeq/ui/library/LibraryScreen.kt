package io.github.raghavsatyadev.openeq.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.data.LibraryCurve
import io.github.raghavsatyadev.openeq.data.SavedProfile
import io.github.raghavsatyadev.openeq.data.StorageState
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.dsp.formatPrecise
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import io.github.raghavsatyadev.openeq.ui.theme.segmentedItemShape

/** Saved PEQ Profiles + IEM / Target FR Curves Library with Import & Export actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
  profiles: List<SavedProfile>,
  curves: List<LibraryCurve>,
  storageState: StorageState = StorageState.Ready,
  selectedIem: FrCurve,
  selectedTarget: FrCurve,
  onSaveCurrent: () -> Unit,
  onOpenImport: () -> Unit,
  onOpenExport: () -> Unit,
  onRetryStorage: () -> Unit = {},
  onLoadProfile: (SavedProfile) -> Unit,
  onToggleFavorite: (Long, Boolean) -> Unit,
  onDeleteProfile: (Long) -> Unit,
  onSelectIem: (FrCurve) -> Unit,
  onFindIem: () -> Unit = {},
  onSelectTarget: (FrCurve) -> Unit,
  onDeleteCurve: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val iems = curves.filter { !it.curve.isTarget }
  val targets = curves.filter { it.curve.isTarget }
  var pendingDeleteProfile by remember { mutableStateOf<SavedProfile?>(null) }
  var pendingDeleteCurve by remember { mutableStateOf<LibraryCurve?>(null) }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (storageState is StorageState.Unavailable) {
        Surface(shape = RoundedCornerShape(20.dp), color = scheme.errorContainer) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text("Encrypted Library Unavailable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onErrorContainer)
              Text(storageState.message, style = MaterialTheme.typography.bodySmall, color = scheme.onErrorContainer)
            }
            FilledTonalButton(onClick = onRetryStorage) { Text("Retry") }
          }
        }
      }
      val actionPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(onClick = onSaveCurrent, contentPadding = actionPadding) {
          Icon(OpenEqIcons.Save, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Save EQ", maxLines = 1, softWrap = false)
        }
        FilledTonalButton(onClick = onOpenImport, contentPadding = actionPadding) {
          Icon(OpenEqIcons.FileOpen, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Import", maxLines = 1, softWrap = false)
        }
        FilledTonalButton(onClick = onOpenExport, contentPadding = actionPadding) {
          Icon(OpenEqIcons.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Export", maxLines = 1, softWrap = false)
        }
      }

    // Saved Profiles
    Text("Saved PEQ Profiles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    if (profiles.isEmpty()) {
      Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
        Text(
          text = "No saved profiles yet. Tune an EQ in Studio or import EqualizerAPO / Poweramp / openeq:// presets.",
          style = MaterialTheme.typography.bodyMedium,
          color = scheme.onSurfaceVariant,
          modifier = Modifier.fillMaxWidth().padding(18.dp),
        )
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        profiles.forEachIndexed { idx, item ->
          Surface(shape = segmentedItemShape(idx, profiles.size), color = scheme.surfaceContainerLow) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              IconButton(onClick = { onToggleFavorite(item.id, !item.favorite) }) {
                Icon(
                  imageVector = if (item.favorite) OpenEqIcons.Star else OpenEqIcons.StarOutline,
                  contentDescription = "Favorite",
                  tint = if (item.favorite) scheme.tertiary else scheme.onSurfaceVariant,
                )
              }
              Column(Modifier.weight(1f)) {
                Text(item.profile.name.ifBlank { "Untitled EQ" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "${item.profile.bands.size} bands · ${formatPrecise(item.profile.preamp)} dB · ${item.source.name}",
                  style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                  color = scheme.onSurfaceVariant,
                )
              }
              FilledTonalButton(onClick = { onLoadProfile(item) }) { Text("Load", maxLines = 1, softWrap = false) }
              IconButton(onClick = { pendingDeleteProfile = item }) {
                Icon(OpenEqIcons.Delete, contentDescription = "Delete profile")
              }
            }
          }
        }
      }
    }

    // IEM Curves
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "IEM & Headphone Curves",
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
      TextButton(onClick = onFindIem) { Text("Find your IEM", maxLines = 1, softWrap = false) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      iems.forEachIndexed { idx, entry ->
        val selected = entry.curve.displayName == selectedIem.displayName
        val shape = segmentedItemShape(idx, iems.size)
        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .clip(shape)
              .then(if (!selected) Modifier.clickable(role = Role.Button) { onSelectIem(entry.curve) } else Modifier),
          shape = shape,
          color = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = entry.curve.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (selected) {
                  ActiveCurveBadge(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                  )
                }
                Text(
                  text = entry.curve.category.ifBlank { "Imported FR" },
                  style = MaterialTheme.typography.bodySmall,
                  color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                )
              }
            }
            if (entry.id != null) {
              IconButton(onClick = { pendingDeleteCurve = entry }) {
                Icon(
                  imageVector = OpenEqIcons.Delete,
                  contentDescription = "Delete curve",
                  tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                )
              }
            }
            if (!selected) {
              FilledTonalButton(onClick = { onSelectIem(entry.curve) }) {
                Text("Use", maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }
    }

    // Target Curves
    Text("Target Curves", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      targets.forEachIndexed { idx, entry ->
        val selected = entry.curve.name == selectedTarget.name
        val shape = segmentedItemShape(idx, targets.size)
        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .clip(shape)
              .then(if (!selected) Modifier.clickable(role = Role.Button) { onSelectTarget(entry.curve) } else Modifier),
          shape = shape,
          color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = entry.curve.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (selected) {
                  ActiveCurveBadge(
                    containerColor = scheme.secondary,
                    contentColor = scheme.onSecondary,
                  )
                }
                Text(
                  text = entry.curve.category,
                  style = MaterialTheme.typography.bodySmall,
                  color = if (selected) scheme.onSecondaryContainer.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                )
              }
            }
            if (!selected) {
              FilledTonalButton(onClick = { onSelectTarget(entry.curve) }) {
                Text("Target", maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }
    }
    }
  }

  pendingDeleteProfile?.let { item ->
    AlertDialog(
      onDismissRequest = { pendingDeleteProfile = null },
      title = { Text("Delete profile?") },
      text = { Text("Remove \"${item.profile.name.ifBlank { "Untitled EQ" }}\" from your encrypted library?") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteProfile(item.id)
            pendingDeleteProfile = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
        ) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { pendingDeleteProfile = null }) { Text("Cancel") } },
    )
  }

  pendingDeleteCurve?.let { entry ->
    AlertDialog(
      onDismissRequest = { pendingDeleteCurve = null },
      title = { Text("Delete imported curve?") },
      text = { Text("Remove \"${entry.curve.displayName}\" from your library?") },
      confirmButton = {
        Button(
          onClick = {
            entry.id?.let(onDeleteCurve)
            pendingDeleteCurve = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
        ) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { pendingDeleteCurve = null }) { Text("Cancel") } },
    )
  }
}

/** Compact non-interactive status badge marking the currently active IEM or Target curve. */
@Composable
private fun ActiveCurveBadge(
  containerColor: Color,
  contentColor: Color,
) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = containerColor,
    contentColor = contentColor,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = OpenEqIcons.CheckCircle,
        contentDescription = null,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = "Active",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Preview(name = "Library Light", widthDp = 412, heightDp = 840)
@Composable
private fun LibraryScreenPreview() =
  OpenEqPreview(dark = false) {
    LibraryScreen(
      profiles = emptyList(),
      curves = StarterLibrary.all.map { LibraryCurve(null, it) },
      selectedIem = StarterLibrary.iems.first(),
      selectedTarget = StarterLibrary.harmanInEar,
      onSaveCurrent = {},
      onOpenImport = {},
      onOpenExport = {},
      onLoadProfile = {},
      onToggleFavorite = { _, _ -> },
      onDeleteProfile = {},
      onSelectIem = {},
      onSelectTarget = {},
      onDeleteCurve = {},
    )
  }
