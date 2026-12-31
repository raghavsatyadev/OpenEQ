package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons

/** Centered Borealis AI-Era selectable pill for equal-width multi-column rows and grids. */
@Composable
fun ChoicePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  semanticsRole: Role = Role.RadioButton,
) {
  EnergyChip(
    onClick = onClick,
    selected = selected,
    modifier = modifier.semantics { role = semanticsRole },
    leadingIcon =
      leadingIcon?.let { icon ->
        { Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(15.dp)) }
      },
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

/** Action pill (non-toggle sibling to [ChoicePill]) using quiet smoked/frost glass. */
@Composable
fun ActionPill(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
) {
  EnergyChip(
    onClick = onClick,
    selected = false,
    modifier = modifier,
    leadingIcon =
      leadingIcon?.let { icon ->
        {
          Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      },
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

/** Multi-column grid of [ChoicePill]s that keeps every row full-width and symmetrical. */
@Composable
fun <T> ChoicePillGrid(
  items: List<T>,
  columns: Int,
  selected: (T) -> Boolean,
  label: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  semanticsRole: Role = Role.RadioButton,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val effectiveWidth = maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)
    val cols =
      when {
        effectiveWidth < 210.dp -> 1
        columns >= 4 && effectiveWidth < 310.dp -> 2
        columns == 3 && effectiveWidth < 325.dp -> 2
        else -> columns.coerceAtLeast(1)
      }
    if (cols == 1) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items.forEach { item ->
          ChoicePill(
            label = label(item),
            selected = selected(item),
            onClick = { onSelect(item) },
            semanticsRole = semanticsRole,
          )
        }
      }
    } else {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items.chunked(cols).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            rowItems.forEach { item ->
              ChoicePill(
                label = label(item),
                selected = selected(item),
                onClick = { onSelect(item) },
                modifier = Modifier.weight(1f),
                semanticsRole = semanticsRole,
              )
            }
          }
        }
      }
    }
  }
}

/** Symmetrical single-row Save / Import / Export bar in smoked glass (primary Save on Library). */
@Composable
fun ProfileActionsRow(
  onSave: () -> Unit,
  onImport: () -> Unit,
  onExport: () -> Unit,
  modifier: Modifier = Modifier,
  primarySave: Boolean = false,
) {
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val showIcons = (maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)) >= 295.dp
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val saveMod = Modifier.weight(1f).flySource(OpenEqFlyKeys.SaveAction)
      if (primarySave) {
        EnergyButton(onClick = onSave, modifier = saveMod) {
          ProfileActionLabel(OpenEqIcons.Save, "Save", showIcons)
        }
      } else {
        EnergySecondaryButton(onClick = onSave, modifier = saveMod) {
          ProfileActionLabel(OpenEqIcons.Save, "Save", showIcons)
        }
      }
      EnergySecondaryButton(onClick = onImport, modifier = Modifier.weight(1f)) {
        ProfileActionLabel(OpenEqIcons.FileOpen, "Import", showIcons)
      }
      EnergySecondaryButton(onClick = onExport, modifier = Modifier.weight(1f)) {
        ProfileActionLabel(OpenEqIcons.Share, "Export", showIcons)
      }
    }
  }
}

@Composable
private fun ProfileActionLabel(icon: ImageVector, text: String, showIcon: Boolean) {
  if (showIcon) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(5.dp))
  }
  Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}
