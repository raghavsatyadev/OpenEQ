package io.github.raghavsatyadev.openeq.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyDockItem
import io.github.raghavsatyadev.appkit.energy.EnergyFloatingDock
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyNavRail
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySnackbarHost
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.energy.energyTopBarColors
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.ui.components.DeviceLinkPill
import io.github.raghavsatyadev.openeq.ui.components.OpenEqFlyKeys
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons

@Composable
internal fun MainChrome(
  active: MainDestination,
  state: StudioUiState,
  snackbarHostState: SnackbarHostState,
  onThemeChange: (AppThemeMode) -> Unit,
  onNavigate: (MainDestination) -> Unit,
  content: @Composable () -> Unit,
) {
  val appHue = LocalAppEnergyHue.current
  val destinations = MainDestination.entries
  val selectedIndex = destinations.indexOf(active).coerceAtLeast(0)
  val dockItems =
    remember(destinations, appHue) {
      destinations.map { dest ->
        val hue =
          when (dest) {
            MainDestination.STUDIO -> appHue
            MainDestination.DEVICES -> EnergyHue.Emerald
            MainDestination.LIBRARY -> EnergyHue.Cobalt
            MainDestination.SETTINGS -> EnergyHue.Violet
          }
        EnergyDockItem(
          label = dest.label,
          hue = hue,
          icon = { _ ->
            Icon(
              imageVector = destIcon(dest),
              contentDescription = dest.label,
              modifier =
                if (dest == MainDestination.LIBRARY) Modifier.flyTarget(OpenEqFlyKeys.LibraryTab, pulseScale = 0.08f)
                else Modifier,
            )
          },
        )
      }
    }

  BoxWithConstraints(Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp
    val expandRail = maxWidth >= 960.dp
    val narrow = maxWidth < 400.dp
    EnergyScaffold(
      snackbarHost = { EnergySnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = energyTopBarColors(),
          title = {
            Text(
              text = "OpenEQ",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          },
          actions = {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(end = 8.dp),
            ) {
              DeviceLinkPill(
                linkState = state.linkState,
                darkTheme = state.theme.isDark,
                onClick = { onNavigate(MainDestination.DEVICES) },
                modifier = if (narrow) Modifier.widthIn(max = 128.dp) else Modifier,
              )
              EnergyThemeToggleButton(
                mode = state.theme,
                onModeChange = onThemeChange,
                toLightLabel = "Switch to light theme",
                toDarkLabel = "Switch to dark theme",
              )
            }
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
            EnergyFloatingDock(
              items = dockItems,
              selectedIndex = selectedIndex,
              onSelect = { onNavigate(destinations[it]) },
              showLabels = true,
            )
          }
        }
      },
    ) { padding ->
      StageLight(hue = { dockItems[selectedIndex].hue }, gain = { 0.36f })
      Row(Modifier.fillMaxSize().padding(padding)) {
        if (useRail) {
          EnergyNavRail(
            items = dockItems,
            selectedIndex = selectedIndex,
            onSelect = { onNavigate(destinations[it]) },
            expanded = expandRail,
          )
        }
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
      }
    }
  }
}

private fun destIcon(dest: MainDestination) =
  when (dest) {
    MainDestination.STUDIO -> OpenEqIcons.GraphicEq
    MainDestination.DEVICES -> OpenEqIcons.Usb
    MainDestination.LIBRARY -> OpenEqIcons.Library
    MainDestination.SETTINGS -> OpenEqIcons.Settings
  }
