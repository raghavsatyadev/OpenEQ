package io.github.raghavsatyadev.openeq.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.openeq.data.LibraryCurve
import io.github.raghavsatyadev.openeq.data.SavedProfile
import io.github.raghavsatyadev.openeq.data.StorageState
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.dsp.formatPrecise
import io.github.raghavsatyadev.openeq.ui.components.ProfileActionsRow
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import io.github.raghavsatyadev.openeq.ui.theme.segmentedItemShape

/** Saved PEQ Profiles + IEM / Target FR Curves Library with Import & Export actions. */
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
  val appHue = LocalAppEnergyHue.current
  val iems = curves.filter { !it.curve.isTarget }
  val targets = curves.filter { it.curve.isTarget }
  var pendingDeleteProfile by remember { mutableStateOf<SavedProfile?>(null) }
  var pendingDeleteCurve by remember { mutableStateOf<LibraryCurve?>(null) }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (storageState is StorageState.Unavailable) {
        GlassPanel(shape = RoundedCornerShape(20.dp), hue = EnergyHue.Coral, glow = { 0.8f }) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(Modifier.weight(1f)) {
              Text("Encrypted Library Unavailable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.error)
              Text(storageState.message, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            EnergySecondaryButton(onClick = onRetryStorage, hue = EnergyHue.Coral) { Text("Retry") }
          }
        }
      }
      ProfileActionsRow(
        onSave = onSaveCurrent,
        onImport = onOpenImport,
        onExport = onOpenExport,
        primarySave = true,
      )

      // Saved Profiles
      EnergySectionHeader(title = "Saved PEQ Profiles", hue = appHue)
      if (profiles.isEmpty()) {
        GlassPanel(shape = RoundedCornerShape(24.dp)) {
          Text(
            text = "No saved profiles yet. Tune an EQ in Studio or import an EqualizerAPO or Poweramp preset or an OpenEQ link.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(18.dp),
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          profiles.forEachIndexed { idx, item ->
            GlassPanel(shape = segmentedItemShape(idx, profiles.size)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                EnergyIconButton(onClick = { onToggleFavorite(item.id, !item.favorite) }) {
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
                EnergySecondaryButton(onClick = { onLoadProfile(item) }) { Text("Load", maxLines = 1, softWrap = false) }
                EnergyIconButton(onClick = { pendingDeleteProfile = item }) {
                  Icon(OpenEqIcons.Delete, contentDescription = "Delete profile")
                }
              }
            }
          }
        }
      }

      // IEM Curves
      EnergySectionHeader(
        title = "IEM & Headphone Curves",
        hue = appHue,
        trailing = {
          EnergyGhostButton(onClick = onFindIem) { Text("Find your IEM", maxLines = 1, softWrap = false) }
        },
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        iems.forEachIndexed { idx, entry ->
          val selected = entry.curve.displayName == selectedIem.displayName
          val shape = segmentedItemShape(idx, iems.size)
          GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = if (selected) scheme.surfaceContainer else scheme.surfaceContainerLow,
            hue = if (selected) appHue else null,
            glow = { if (selected) 0.72f else 0f },
            onClick = if (!selected) ({ onSelectIem(entry.curve) }) else null,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = entry.curve.displayName,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = scheme.onSurface,
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (selected) ActiveCurveBadge(hue = appHue)
                  Text(
                    text = entry.curve.category.ifBlank { "Imported FR" },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
              }
              if (entry.id != null) {
                EnergyIconButton(onClick = { pendingDeleteCurve = entry }) {
                  Icon(
                    imageVector = OpenEqIcons.Delete,
                    contentDescription = "Delete curve",
                    tint = scheme.onSurfaceVariant,
                  )
                }
              }
              if (!selected) {
                EnergySecondaryButton(onClick = { onSelectIem(entry.curve) }) {
                  Text("Use", maxLines = 1, softWrap = false)
                }
              }
            }
          }
        }
      }

      // Target Curves
      EnergySectionHeader(title = "Target Curves", hue = EnergyHue.Cobalt)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        targets.forEachIndexed { idx, entry ->
          val selected = entry.curve.name == selectedTarget.name
          val shape = segmentedItemShape(idx, targets.size)
          GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = if (selected) scheme.surfaceContainer else scheme.surfaceContainerLow,
            hue = if (selected) EnergyHue.Cobalt else null,
            glow = { if (selected) 0.72f else 0f },
            onClick = if (!selected) ({ onSelectTarget(entry.curve) }) else null,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = entry.curve.name,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = scheme.onSurface,
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (selected) ActiveCurveBadge(hue = EnergyHue.Cobalt)
                  Text(
                    text = entry.curve.category,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
              }
              if (!selected) {
                EnergySecondaryButton(onClick = { onSelectTarget(entry.curve) }) {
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
    EnergyDialog(
      onDismissRequest = { pendingDeleteProfile = null },
      hue = EnergyHue.Coral,
      title = { Text("Delete profile?") },
      text = { Text("Remove \"${item.profile.name.ifBlank { "Untitled EQ" }}\" from your encrypted library?") },
      confirmButton = {
        EnergyButton(
          onClick = {
            onDeleteProfile(item.id)
            pendingDeleteProfile = null
          },
          hue = EnergyHue.Coral,
        ) { Text("Delete") }
      },
      dismissButton = { EnergyGhostButton(onClick = { pendingDeleteProfile = null }) { Text("Cancel") } },
    )
  }

  pendingDeleteCurve?.let { entry ->
    EnergyDialog(
      onDismissRequest = { pendingDeleteCurve = null },
      hue = EnergyHue.Coral,
      title = { Text("Delete imported curve?") },
      text = { Text("Remove \"${entry.curve.displayName}\" from your library?") },
      confirmButton = {
        EnergyButton(
          onClick = {
            entry.id?.let(onDeleteCurve)
            pendingDeleteCurve = null
          },
          hue = EnergyHue.Coral,
        ) { Text("Delete") }
      },
      dismissButton = { EnergyGhostButton(onClick = { pendingDeleteCurve = null }) { Text("Cancel") } },
    )
  }
}

/** Compact non-interactive status badge marking the currently active IEM or Target curve. */
@Composable
private fun ActiveCurveBadge(hue: EnergyHue) {
  EnergyBadge(hue = hue, filled = true) {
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
