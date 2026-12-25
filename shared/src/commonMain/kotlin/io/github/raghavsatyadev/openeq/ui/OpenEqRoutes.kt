package io.github.raghavsatyadev.openeq.ui

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.ai.AiConfig
import io.github.raghavsatyadev.openeq.ai.TastePreset
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.data.SavedProfile
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.dsp.AutoEqConfig
import io.github.raghavsatyadev.openeq.dsp.EasyEqState
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.data.IemEntry
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.TargetAdjustment
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Serializable internal data object OnboardingRoute : NavKey
@Serializable internal data object StudioRoute : NavKey
@Serializable internal data object DevicesRoute : NavKey
@Serializable internal data object LibraryRoute : NavKey
@Serializable internal data object SettingsRoute : NavKey

internal val OpenEqNavConfig = SavedStateConfiguration {
  serializersModule = SerializersModule {
    polymorphic(NavKey::class) {
      subclass(OnboardingRoute::class, OnboardingRoute.serializer())
      subclass(StudioRoute::class, StudioRoute.serializer())
      subclass(DevicesRoute::class, DevicesRoute.serializer())
      subclass(LibraryRoute::class, LibraryRoute.serializer())
      subclass(SettingsRoute::class, SettingsRoute.serializer())
    }
  }
}

internal fun MainDestination.toRoute(): NavKey =
  when (this) {
    MainDestination.STUDIO -> StudioRoute
    MainDestination.DEVICES -> DevicesRoute
    MainDestination.LIBRARY -> LibraryRoute
    MainDestination.SETTINGS -> SettingsRoute
  }

internal fun NavKey?.toDestination(): MainDestination =
  when (this) {
    DevicesRoute -> MainDestination.DEVICES
    LibraryRoute -> MainDestination.LIBRARY
    SettingsRoute -> MainDestination.SETTINGS
    else -> MainDestination.STUDIO
  }

data class OpenEqShellActions(
  val onThemeChange: (AppThemeMode) -> Unit = {},
  val onCompleteOnboarding: (ExperienceLevel?) -> Unit = {},
  val onExperienceLevel: (ExperienceLevel) -> Unit = {},
  val onRerunOnboarding: () -> Unit = {},
  val onSelectDestination: (MainDestination) -> Unit = {},
  val onSelectSection: (StudioSection) -> Unit = {},
  val onSelectBand: (Int?) -> Unit = {},
  val onDragBand: (Int, Double, Double) -> Unit = { _, _, _ -> },
  val onUpdateBand: (Int, (EqBand) -> EqBand) -> Unit = { _, _ -> },
  val onAddBand: () -> Unit = {},
  val onRemoveBand: (Int) -> Unit = {},
  val onAutoPreamp: (Boolean) -> Unit = {},
  val onPreamp: (Double) -> Unit = {},
  val onApplySafePreamp: () -> Unit = {},
  val onResetFlat: () -> Unit = {},
  val onUpdateEasyEq: (EasyEqState) -> Unit = {},
  val onTastePrompt: (String) -> Unit = {},
  val onGenerateTaste: (String?) -> Unit = {},
  val onSelectTastePreset: (TastePreset) -> Unit = {},
  val onSaveAiConfig: (AiConfig) -> Unit = {},
  val onTargetAdjustment: (TargetAdjustment) -> Unit = {},
  val onNormalizationChange: (Normalization) -> Unit = {},
  val onAutoEqConfig: (AutoEqConfig) -> Unit = {},
  val onRunAutoEq: () -> Unit = {},
  val onToggleOverlay: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit = { _, _, _, _, _ -> },
  val onTogglePink: () -> Unit = {},
  val onToggleTone: () -> Unit = {},
  val onToggleSweep: () -> Unit = {},
  val onToggleTrack: () -> Unit = {},
  val onPickWav: () -> Unit = {},
  val onToneHz: (Double) -> Unit = {},
  val onDemoEqEnabled: (Boolean) -> Unit = {},
  val onDemoVolume: (Double) -> Unit = {},
  val onStopDemo: () -> Unit = {},
  val onSaveProfile: (String?) -> Unit = {},
  val onOpenExport: () -> Unit = {},
  val onCloseExport: () -> Unit = {},
  val onSetImportDialog: (Boolean) -> Unit = {},
  val onPickImportFile: () -> Unit = {},
  val onImportText: (String, String) -> Unit = { _, _ -> },
  val onLoadProfile: (SavedProfile) -> Unit = {},
  val onDismissEqReview: () -> Unit = {},
  val onUndoEqLoad: () -> Unit = {},
  val onToggleFavorite: (Long, Boolean) -> Unit = { _, _ -> },
  val onDeleteProfile: (Long) -> Unit = {},
  val onSelectIem: (FrCurve) -> Unit = {},
  val onDownloadIem: (IemEntry) -> Unit = {},
  val onOpenIemPicker: () -> Unit = {},
  val onDismissIemPicker: () -> Unit = {},
  val onIemNotListed: () -> Unit = {},
  val onSelectTarget: (FrCurve) -> Unit = {},
  val onDeleteCurve: (Long) -> Unit = {},
  val onRetryStorage: () -> Unit = {},
  val onScanUsb: () -> Unit = {},
  val onScanBle: () -> Unit = {},
  val onConnectDevice: (DeviceDescriptor) -> Unit = {},
  val onPickModel: (DeviceDescriptor, String) -> Unit = { _, _ -> },
  val onDismissModelPicker: () -> Unit = {},
  val onConnectNetwork: (String, String) -> Unit = { _, _ -> },
  val onDisconnect: () -> Unit = {},
  val onPull: () -> Unit = {},
  val onPush: () -> Unit = {},
  val onConfirmDangerousPush: () -> Unit = {},
  val onDismissDangerousPush: () -> Unit = {},
  val onRestoreOriginal: () -> Unit = {},
  val onResetDeviceFlat: () -> Unit = {},
  val onSelectSlot: (Int) -> Unit = {},
  val onUpdateExtra: (ExtraChange) -> Unit = {},
  val onClearSnackbar: () -> Unit = {},
  val onClearSavedPresetEvent: () -> Unit = {},
  val onSaveExportFile: (String, String) -> Unit = { _, _ -> },
)
