package io.github.raghavsatyadev.openeq.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import io.github.raghavsatyadev.appkit.motion.flySource
import io.github.raghavsatyadev.appkit.theme.ui.filterChipEdge
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons

/**
 * Centered Material 3 Expressive selectable pill designed for equal-width multi-column rows and
 * 2/3-column grids (where stock [androidx.compose.material3.FilterChip] left-aligns content and
 * reserves 32.dp fixed horizontal padding). Preserves full 48.dp interactive touch height via
 * Material 3 [Surface].
 */
@Composable
fun ChoicePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  semanticsRole: Role = Role.RadioButton,
) {
  val scheme = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(12.dp)
  val container = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh
  val content = if (selected) scheme.onSecondaryContainer else scheme.onSurface

  Surface(
    selected = selected,
    onClick = onClick,
    modifier = modifier.defaultMinSize(minHeight = 34.dp).semantics { role = semanticsRole },
    shape = shape,
    color = container,
    contentColor = content,
    border = filterChipEdge(selected),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
      }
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
}

/**
 * Action pill (non-toggle sibling to [ChoicePill], e.g. "WAV" picker in the single-row Audio Demo
 * strip) so mixed toggle + action rows align cleanly in height, padding, and typography.
 */
@Composable
fun ActionPill(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
) {
  val scheme = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(12.dp)
  Surface(
    onClick = onClick,
    modifier = modifier.defaultMinSize(minHeight = 34.dp),
    shape = shape,
    color = scheme.surfaceContainerHigh,
    contentColor = scheme.onSurface,
    border = filterChipEdge(false),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          modifier = Modifier.size(15.dp),
          tint = scheme.primary,
        )
        Spacer(Modifier.width(4.dp))
      }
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
}

/**
 * Multi-column grid of [ChoicePill]s that keeps every row full-width and symmetrical (2 or 3 per
 * row, never 1 chip stranded per row). Steps down column count cleanly at narrow widths or large
 * accessibility font scales.
 */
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
        verticalArrangement = Arrangement.spacedBy(0.dp),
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

/**
 * Symmetrical single-row Save / Import / Export bar used in Studio and Library so the 3 sibling
 * actions always stay aligned on one row instead of orphaning Export onto a second line.
 */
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
    val pad = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val saveMod = Modifier.weight(1f).flySource(OpenEqFlyKeys.SaveAction)
      if (primarySave) {
        Button(onClick = onSave, modifier = saveMod, contentPadding = pad) {
          ProfileActionLabel(OpenEqIcons.Save, "Save", showIcons)
        }
      } else {
        FilledTonalButton(onClick = onSave, modifier = saveMod, contentPadding = pad) {
          ProfileActionLabel(OpenEqIcons.Save, "Save", showIcons)
        }
      }
      FilledTonalButton(onClick = onImport, modifier = Modifier.weight(1f), contentPadding = pad) {
        ProfileActionLabel(OpenEqIcons.FileOpen, "Import", showIcons)
      }
      FilledTonalButton(onClick = onExport, modifier = Modifier.weight(1f), contentPadding = pad) {
        ProfileActionLabel(OpenEqIcons.Share, "Export", showIcons)
      }
    }
  }
}

@Composable
private fun ProfileActionLabel(icon: ImageVector, text: String, showIcon: Boolean) {
  if (showIcon) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(6.dp))
  }
  Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}
