package io.github.raghavsatyadev.openeq.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsHost
import io.github.raghavsatyadev.appkit.motion.LocalReduceMotion
import io.github.raghavsatyadev.appkit.updater.ui.UpdateDialog
import io.github.raghavsatyadev.openeq.OpenEqServices
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Root Compose entry shared by Android and Desktop. Uses process-scoped [OpenEqServices.studio]. */
@Composable
fun OpenEqApp(
  services: OpenEqServices,
  hooks: PlatformHooks,
  deepLinks: Flow<String>? = null,
  usbAttachEvents: Flow<Unit>? = null,
  bleScanEvents: Flow<Unit>? = null,
  wrapTheme: Boolean = true,
) {
  val scope = rememberCoroutineScope()
  val controller = services.studio
  val state by controller.state.collectAsState()

  LaunchedEffect(deepLinks) { deepLinks?.collect { uri -> controller.handleDeepLink(uri) } }
  LaunchedEffect(usbAttachEvents) { usbAttachEvents?.collect { controller.handleUsbAttached() } }
  LaunchedEffect(bleScanEvents) { bleScanEvents?.collect { controller.scanDevices(includeBle = true) } }

  val actions =
    remember(controller, hooks, scope) {
      OpenEqShellActions(
        onThemeChange = controller::setTheme,
        onCompleteOnboarding = controller::completeOnboarding,
        onExperienceLevel = controller::setExperienceLevel,
        onRerunOnboarding = controller::rerunOnboarding,
        onSelectDestination = controller::setDestination,
        onSelectSection = controller::setStudioSection,
        onSelectBand = controller::selectBand,
        onDragBand = { idx, hz, db ->
          controller.updateBand(idx) { b ->
            if (b.type.usesGain) b.copy(freq = hz, gain = db) else b.copy(freq = hz)
          }
        },
        onUpdateBand = controller::updateBand,
        onAddBand = controller::addBand,
        onRemoveBand = controller::removeBand,
        onAutoPreamp = controller::setAutoPreamp,
        onPreamp = controller::setPreamp,
        onApplySafePreamp = controller::applySafePreamp,
        onResetFlat = controller::resetEqFlat,
        onUpdateEasyEq = controller::updateEasyEq,
        onTastePrompt = controller::setTastePrompt,
        onGenerateTaste = controller::generateTastePresets,
        onSelectTastePreset = controller::applyTastePreset,
        onSaveAiConfig = controller::saveAiConfig,
        onTargetAdjustment = controller::setTargetAdjustment,
        onNormalizationChange = controller::setNormalization,
        onAutoEqConfig = controller::updateAutoEqConfig,
        onRunAutoEq = controller::runAutoEq,
        onToggleOverlay = controller::toggleGraphOverlay,
        onTogglePink = controller::togglePinkNoise,
        onToggleTone = controller::toggleTone,
        onToggleSweep = controller::toggleSweep,
        onToggleTrack = controller::toggleLoadedTrack,
        onPickWav = {
          scope.launch {
            runCatching { hooks.pickWavFile?.invoke() }
              .onSuccess { picked -> picked?.let { (name, bytes) -> controller.loadWavTrack(name, bytes) } }
              .onFailure { controller.showToast(it.message ?: "Could not open WAV file") }
          }
        },
        onToneHz = controller::setDemoToneHz,
        onDemoEqEnabled = controller::setDemoEqEnabled,
        onDemoVolume = controller::setDemoVolume,
        onStopDemo = controller::stopDemo,
        onSaveProfile = controller::saveCurrentProfile,
        onOpenExport = controller::openExportModal,
        onCloseExport = controller::closeExportModal,
        onSetImportDialog = controller::setImportDialog,
        onPickImportFile = {
          scope.launch {
            runCatching { hooks.pickTextFile?.invoke() }
              .onSuccess { picked -> picked?.let { (name, text) -> controller.importText(text, name) } }
              .onFailure { controller.showToast(it.message ?: "Could not read file") }
          }
        },
        onImportText = controller::importText,
        onLoadProfile = controller::loadSavedProfile,
        onDismissEqReview = controller::dismissEqReview,
        onUndoEqLoad = controller::undoEqLoad,
        onToggleFavorite = controller::toggleFavorite,
        onDeleteProfile = controller::deleteSavedProfile,
        onSelectIem = controller::selectIem,
        onDownloadIem = controller::downloadIem,
        onOpenIemPicker = controller::openIemPicker,
        onDismissIemPicker = controller::dismissIemPicker,
        onIemNotListed = controller::markIemNotListed,
        onSelectTarget = controller::selectTarget,
        onDeleteCurve = controller::deleteImportedCurve,
        onRetryStorage = controller::retryOpenStorage,
        onScanUsb = { controller.scanDevices(includeBle = false) },
        onScanBle = { controller.scanDevices(includeBle = true) },
        onConnectDevice = controller::onDeviceTapped,
        onPickModel = controller::connectDevice,
        onDismissModelPicker = controller::dismissModelPicker,
        onConnectNetwork = controller::connectNetworkDevice,
        onDisconnect = controller::disconnectDevice,
        onPull = controller::pullFromDevice,
        onPush = { controller.requestPushToDevice() },
        onConfirmDangerousPush = controller::confirmDangerousPush,
        onDismissDangerousPush = controller::dismissPushConfirmation,
        onRestoreOriginal = controller::restoreDeviceOriginal,
        onResetDeviceFlat = controller::resetDeviceFlat,
        onSelectSlot = controller::selectDeviceSlot,
        onUpdateExtra = controller::updateDeviceExtra,
        onClearSnackbar = controller::clearSnackbar,
        onClearSavedPresetEvent = controller::clearSavedPresetEvent,
        onSaveExportFile = { name, content ->
          scope.launch {
            runCatching { hooks.saveTextFile?.invoke(name, content) ?: false }
              .onSuccess { saved -> if (saved) controller.showToast("Saved $name") }
              .onFailure { controller.showToast(it.message ?: "Could not save file") }
          }
        },
      )
    }

  val content: @Composable () -> Unit = {
    OpenEqShell(state = state, hooks = hooks, actions = actions)
    DiagnosticsHost()
    UpdateDialog(LocalAppUpdates.current)
  }

  CompositionLocalProvider(LocalReduceMotion provides (LocalReduceMotion.current || hooks.reduceMotion)) {
    if (wrapTheme) OpenEqTheme(mode = state.theme) { content() } else content()
  }
}
