@file:OptIn(ExperimentalSharedTransitionApi::class)

package io.github.raghavsatyadev.openeq.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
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
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import io.github.raghavsatyadev.appkit.motion.FlyToTargetHost
import io.github.raghavsatyadev.appkit.motion.flyTarget
import io.github.raghavsatyadev.appkit.motion.rememberFlyToTargetState
import io.github.raghavsatyadev.appkit.nav3.LocalSharedTransitionScope
import io.github.raghavsatyadev.appkit.nav3.NavTransitions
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
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.NormalizeMode
import io.github.raghavsatyadev.openeq.ui.components.DangerousPushDialog
import io.github.raghavsatyadev.openeq.ui.components.DeviceLinkPill
import io.github.raghavsatyadev.openeq.ui.components.OpenEqFlyKeys
import io.github.raghavsatyadev.openeq.ui.components.SaveProfileNameDialog
import io.github.raghavsatyadev.openeq.ui.components.SavedPresetCurveChip
import io.github.raghavsatyadev.openeq.ui.devices.DevicesScreen
import io.github.raghavsatyadev.openeq.ui.library.EqReviewDialog
import io.github.raghavsatyadev.openeq.ui.library.ExportProfileDialog
import io.github.raghavsatyadev.openeq.ui.library.IemPickerDialog
import io.github.raghavsatyadev.openeq.ui.library.ImportContentDialog
import io.github.raghavsatyadev.openeq.ui.library.LibraryScreen
import io.github.raghavsatyadev.openeq.ui.onboarding.OpenEqOnboardingScreen
import io.github.raghavsatyadev.openeq.ui.settings.SettingsScreen
import io.github.raghavsatyadev.openeq.ui.studio.StudioScreen
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Stateless adaptive shell with real Navigation 3 routes for matching predictive back. */
@Composable
fun OpenEqShell(
  state: StudioUiState,
  hooks: PlatformHooks,
  actions: OpenEqShellActions,
  showDiagnosticsSection: Boolean = true,
) {
  val backStack = rememberNavBackStack(OpenEqNavConfig, StudioRoute)
  val flyState = rememberFlyToTargetState()
  var saveNameDialogOpen by remember { mutableStateOf(false) }
  var pendingSaveSourceKey by remember { mutableStateOf(OpenEqFlyKeys.SaveAction) }
  var pendingSaveOrigin by remember { mutableStateOf<Offset?>(null) }
  val openSaveDialog: (String) -> Unit = remember(flyState) {
    { sourceKey ->
      pendingSaveSourceKey = sourceKey
      pendingSaveOrigin = flyState.sourceBounds(sourceKey)?.center
      saveNameDialogOpen = true
    }
  }

  val navigateTo: (MainDestination) -> Unit = remember(backStack, actions) {
    { dest ->
      actions.onSelectDestination(dest)
      val route = dest.toRoute()
      if (backStack.lastOrNull() != route) {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        if (backStack.isEmpty()) backStack.add(StudioRoute)
        if (route != StudioRoute) backStack.add(route)
      }
    }
  }

  val latestState by rememberUpdatedState(state)
  val latestActions by rememberUpdatedState(actions)
  val latestHooks by rememberUpdatedState(hooks)
  val latestNavigateTo by rememberUpdatedState(navigateTo)

  // Sync programmatic destination switches (deep links, imports, profile load) into Nav3 backStack.
  LaunchedEffect(state.activeDestination, state.onboardingComplete) {
    if (!state.onboardingComplete) return@LaunchedEffect
    val wanted = state.activeDestination.toRoute()
    if (backStack.lastOrNull() != wanted) {
      latestNavigateTo(state.activeDestination)
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(state.snackbar) {
    val msg = state.snackbar ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    latestActions.onClearSnackbar()
  }

  // Launch preset curve-chip flight ONLY after encrypted DB save succeeds.
  LaunchedEffect(state.lastSavedPresetEvent?.id) {
    val event = state.lastSavedPresetEvent ?: return@LaunchedEffect
    val origin =
      flyState.sourceBounds(pendingSaveSourceKey)?.center
        ?: pendingSaveOrigin
        ?: flyState.sourceBounds(OpenEqFlyKeys.SaveAction)?.center
    if (origin != null) {
      flyState.launchFrom(origin, OpenEqFlyKeys.LibraryTab, maxDurationMillis = 480) {
        SavedPresetCurveChip(name = event.name, bands = event.bands)
      }
    }
    latestActions.onClearSavedPresetEvent()
  }

  val cycleNorm: () -> Unit = remember {
    {
      val cur = latestState.normalization
      val next =
        when {
          cur.mode == NormalizeMode.Frequency && cur.freq < 750.0 -> Normalization(NormalizeMode.Frequency, 1000.0, 0.0)
          cur.mode == NormalizeMode.Frequency -> Normalization(NormalizeMode.Midrange, 1000.0, 0.0)
          else -> Normalization(NormalizeMode.Frequency, 500.0, 0.0)
        }
      latestActions.onNormalizationChange(next)
    }
  }

  val provider =
    remember(showDiagnosticsSection) {
      entryProvider<NavKey> {
        entry<StudioRoute>(metadata = NavTransitions.TabMetadata) {
          StudioScreen(
            state = latestState,
            canPickWav = latestHooks.pickWavFile != null,
            onSelectSection = latestActions.onSelectSection,
            onSelectBand = latestActions.onSelectBand,
            onDragBand = latestActions.onDragBand,
            onUpdateBand = latestActions.onUpdateBand,
            onAddBand = latestActions.onAddBand,
            onRemoveBand = latestActions.onRemoveBand,
            onAutoPreamp = latestActions.onAutoPreamp,
            onPreamp = latestActions.onPreamp,
            onApplySafePreamp = latestActions.onApplySafePreamp,
            onResetFlat = latestActions.onResetFlat,
            onUpdateEasyEq = latestActions.onUpdateEasyEq,
            onTastePrompt = latestActions.onTastePrompt,
            onGenerateTaste = latestActions.onGenerateTaste,
            onSelectTastePreset = latestActions.onSelectTastePreset,
            onOpenAiSettings = { latestNavigateTo(MainDestination.SETTINGS) },
            onTargetAdjustment = latestActions.onTargetAdjustment,
            onCycleNormalization = cycleNorm,
            onOpenCurvePicker = { latestNavigateTo(MainDestination.LIBRARY) },
            onAutoEqConfig = latestActions.onAutoEqConfig,
            onRunAutoEq = latestActions.onRunAutoEq,
            onToggleOverlay = latestActions.onToggleOverlay,
            onTogglePink = latestActions.onTogglePink,
            onToggleTone = latestActions.onToggleTone,
            onToggleSweep = latestActions.onToggleSweep,
            onToggleTrack = latestActions.onToggleTrack,
            onPickWav = latestActions.onPickWav,
            onToneHz = latestActions.onToneHz,
            onDemoEqEnabled = latestActions.onDemoEqEnabled,
            onDemoVolume = latestActions.onDemoVolume,
            onStopDemo = latestActions.onStopDemo,
            onSaveProfile = { openSaveDialog(OpenEqFlyKeys.SaveAction) },
            onSaveTastePreset = { openSaveDialog(OpenEqFlyKeys.TasteSaveAction) },
            onOpenExport = latestActions.onOpenExport,
            onPushToDevice = latestActions.onPush,
            onOpenImport = { latestActions.onSetImportDialog(true) },
            onChangeIem = latestActions.onOpenIemPicker,
          )
        }
        entry<DevicesRoute>(metadata = NavTransitions.TabMetadata) {
          DevicesScreen(
            linkState = latestState.linkState,
            scan = latestState.deviceScan,
            history = latestState.deviceHistory,
            pendingModelPicker = latestState.pendingModelPicker,
            darkTheme = latestState.theme.isDark,
            onScanUsb = latestActions.onScanUsb,
            onScanBle = latestActions.onScanBle,
            onRequestBtPermissions = latestHooks.requestBluetoothPermissions,
            onRequestLocalNetworkPermission = latestHooks.requestLocalNetworkPermission,
            onConnectDevice = latestActions.onConnectDevice,
            onPickModel = latestActions.onPickModel,
            onDismissModelPicker = latestActions.onDismissModelPicker,
            onConnectNetwork = latestActions.onConnectNetwork,
            onDisconnect = latestActions.onDisconnect,
            onPull = latestActions.onPull,
            onPush = latestActions.onPush,
            onRestoreOriginal = latestActions.onRestoreOriginal,
            onResetFlat = latestActions.onResetDeviceFlat,
            onSelectSlot = latestActions.onSelectSlot,
            onUpdateExtra = latestActions.onUpdateExtra,
            confirmedIem = latestState.confirmedIem,
            onChangeIem = latestActions.onOpenIemPicker,
          )
        }
        entry<LibraryRoute>(metadata = NavTransitions.TabMetadata) {
          LibraryScreen(
            profiles = latestState.savedProfiles,
            curves = latestState.libraryCurves,
            storageState = latestState.storageState,
            selectedIem = latestState.selectedIem,
            selectedTarget = latestState.selectedTarget,
            onSaveCurrent = { openSaveDialog(OpenEqFlyKeys.SaveAction) },
            onOpenImport = { latestActions.onSetImportDialog(true) },
            onOpenExport = latestActions.onOpenExport,
            onRetryStorage = latestActions.onRetryStorage,
            onLoadProfile = {
              latestActions.onLoadProfile(it)
              latestNavigateTo(MainDestination.STUDIO)
            },
            onToggleFavorite = latestActions.onToggleFavorite,
            onDeleteProfile = latestActions.onDeleteProfile,
            onSelectIem = latestActions.onSelectIem,
            onFindIem = latestActions.onOpenIemPicker,
            onSelectTarget = latestActions.onSelectTarget,
            onDeleteCurve = latestActions.onDeleteCurve,
          )
        }
        entry<SettingsRoute>(metadata = NavTransitions.TabMetadata) {
          SettingsScreen(
            theme = latestState.theme, aiConfig = latestState.aiConfig,
            onDeviceStatus = latestState.onDeviceAiStatus, showDiagnosticsSection = showDiagnosticsSection,
            onThemeChange = latestActions.onThemeChange, onSaveAiConfig = latestActions.onSaveAiConfig,
            onRerunOnboarding = latestActions.onRerunOnboarding,
            aiConfigSaving = latestState.aiConfigSaving, aiConfigError = latestState.aiConfigError,
            level = latestState.level, onLevelChange = latestActions.onExperienceLevel,
            onOpenRelatedApp = latestHooks.openRelatedApp,
          )
        }
      }
    }

  val pushSpec = remember { NavTransitions.push<NavKey>() }
  val popSpec = remember { NavTransitions.pop<NavKey>() }
  val predictivePopSpec = remember { NavTransitions.predictivePop<NavKey>() }

  AnimatedContent(
    targetState = state.onboardingComplete,
    transitionSpec = { NavTransitions.fadeThrough() },
    label = "openeq-root-shell",
  ) { onboardingComplete ->
    if (!onboardingComplete) {
      Box(Modifier.fillMaxSize()) {
        OpenEqOnboardingScreen(
          theme = state.theme,
          onThemeChange = actions.onThemeChange,
          initialLevel = state.storedLevel,
          onComplete = { level ->
            // The guide can be run again from Settings; it always ends in the Studio.
            navigateTo(MainDestination.STUDIO)
            actions.onCompleteOnboarding(level)
          },
        )
      }
    } else {
      val currentDest = backStack.lastOrNull().toDestination()
      FlyToTargetHost(modifier = Modifier.fillMaxSize(), state = flyState) {
        MainChrome(currentDest, state, snackbarHostState, actions.onThemeChange, navigateTo) {
          SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
              val onBack: () -> Unit = {
                if (backStack.size > 1) {
                  backStack.removeAt(backStack.lastIndex)
                  actions.onSelectDestination(backStack.lastOrNull().toDestination())
                }
              }
              val entries =
                rememberDecoratedNavEntries(
                  backStack = backStack,
                  entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                  entryProvider = provider,
                )
              val sceneState =
                rememberSceneState(
                  entries = entries,
                  sceneStrategies = listOf(SinglePaneSceneStrategy()),
                  sharedTransitionScope = this,
                  onBack = onBack,
                )
              val backEventState = rememberNavigationEventState(sceneState)
              NavigationBackHandler(sceneState, backEventState, onBackCompleted = onBack)
              NavDisplay(
                sceneState = sceneState,
                navigationEventState = backEventState,
                transitionSpec = pushSpec,
                popTransitionSpec = popSpec,
                predictivePopTransitionSpec = predictivePopSpec,
              )
            }
          }
        }
      }
    }
  }

  state.pendingPushConfirmation?.let { pending ->
    DangerousPushDialog(
      pending = pending,
      onApplySafePreampAndCancel = {
        actions.onApplySafePreamp()
        actions.onDismissDangerousPush()
      },
      onDismiss = actions.onDismissDangerousPush,
      onConfirmAnyway = actions.onConfirmDangerousPush,
    )
  }

  state.exportModalProfile?.let { profile ->
    ExportProfileDialog(
      profile = profile,
      canSaveFile = hooks.saveTextFile != null,
      onCopy = hooks.copyToClipboard,
      onSaveFile = actions.onSaveExportFile,
      onDismiss = actions.onCloseExport,
    )
  }

  // Steps aside for the import dialog and returns if no measurement was imported.
  state.iemPicker?.takeIf { state.onboardingComplete && !state.importDialogOpen }?.let { request ->
    IemPickerDialog(
      request = request,
      curves = state.libraryCurves,
      database = state.iemDatabase,
      download = state.iemDownload,
      current = state.confirmedIem,
      onSelect = actions.onSelectIem,
      onDownload = actions.onDownloadIem,
      onImport = { actions.onSetImportDialog(true) },
      onNotListed = actions.onIemNotListed,
      onDismiss = actions.onDismissIemPicker,
    )
  }

  if (state.importDialogOpen) {
    ImportContentDialog(
      canPickFile = hooks.pickTextFile != null,
      onPickFile = actions.onPickImportFile,
      onImportText = actions.onImportText,
      onDismiss = { actions.onSetImportDialog(false) },
    )
  }

  state.eqReview?.takeIf { state.onboardingComplete && !state.importDialogOpen }?.let { review ->
    EqReviewDialog(
      review = review,
      showBands = state.level != ExperienceLevel.BEGINNER,
      linkedDevice = state.connectedSession?.device?.name,
      onUndo = actions.onUndoEqLoad,
      onKeep = actions.onDismissEqReview,
    )
  }

  if (saveNameDialogOpen) {
    SaveProfileNameDialog(
      initialName = state.profileName,
      onConfirm = { actions.onSaveProfile(it); saveNameDialogOpen = false },
      onDismiss = { saveNameDialogOpen = false },
    )
  }
}

@Composable
private fun MainChrome(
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

@Preview(name = "OpenEQ Shell Light", widthDp = 412, heightDp = 880)
@Composable
private fun OpenEqShellLightPreview() = OpenEqPreview(dark = false) {
  OpenEqShell(StudioUiState(onboardingComplete = true), PlatformHooks(), OpenEqShellActions(), showDiagnosticsSection = false)
}

@Preview(name = "OpenEQ Shell Desktop Dark", widthDp = 1280, heightDp = 800)
@Composable
private fun OpenEqShellDesktopDarkPreview() = OpenEqPreview(dark = true) {
  OpenEqShell(StudioUiState(theme = AppThemeMode.DARK, onboardingComplete = true), PlatformHooks(isDesktop = true), OpenEqShellActions(), showDiagnosticsSection = false)
}
