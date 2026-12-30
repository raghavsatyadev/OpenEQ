package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.appkit.components.RelatedAppItem
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.ai.AiConfig
import io.github.raghavsatyadev.openeq.ai.OnDeviceAiStatus
import io.github.raghavsatyadev.openeq.ai.TastePreset
import io.github.raghavsatyadev.openeq.audio.AudioDemoState
import io.github.raghavsatyadev.openeq.data.DeviceHistoryEntity
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.data.IemEntry
import io.github.raghavsatyadev.openeq.data.LibraryCurve
import io.github.raghavsatyadev.openeq.data.SavedProfile
import io.github.raghavsatyadev.openeq.data.StorageState
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.DeviceScan
import io.github.raghavsatyadev.openeq.device.HardwareLinkState
import io.github.raghavsatyadev.openeq.dsp.AutoEqConfig
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EasyEqState
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.EqProfile
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.SafetyAssessment
import io.github.raghavsatyadev.openeq.dsp.SafetyGuard
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import io.github.raghavsatyadev.openeq.dsp.TargetAdjustment

enum class StudioSection(val label: String) {
  PEQ("PEQ"),
  EASY_EQ("Easy EQ"),
  AI_TASTE("AI Taste"),
  AUTO_EQ("AutoEQ"),
}

/** Studio sections a level can open, in tab order. */
val ExperienceLevel.sections: List<StudioSection>
  get() =
    when (this) {
      ExperienceLevel.BEGINNER -> listOf(StudioSection.AI_TASTE)
      ExperienceLevel.INTERMEDIATE -> listOf(StudioSection.EASY_EQ, StudioSection.AI_TASTE)
      ExperienceLevel.ADVANCED -> StudioSection.entries
    }

enum class MainDestination(val label: String) {
  STUDIO("Studio"),
  DEVICES("Devices"),
  LIBRARY("Library"),
  SETTINGS("Settings"),
}

data class PendingPushConfirmation(
  val targetSlot: Int?,
  val activate: Boolean,
  val safety: SafetyAssessment,
  val deviceName: String,
  val deviceKey: String,
  val hasBackup: Boolean = false,
  /** Exact snapshot reviewed in the confirmation dialog so live edits can never alter what gets pushed. */
  val snapshotBands: List<EqBand>,
  val snapshotPreamp: Double,
  val syncStudioOnConfirm: Boolean = false,
  val doneMessage: String = "Saved EQ to device",
)

/** Emitted only after a profile is persisted to the encrypted library database. */
data class SavedPresetEvent(
  val id: Long,
  val name: String,
  val bands: List<EqBand>,
)

data class StudioUiState(
  val theme: AppThemeMode = AppThemeMode.LIGHT,
  val onboardingComplete: Boolean = false,
  val storedLevel: ExperienceLevel? = null,
  val activeDestination: MainDestination = MainDestination.STUDIO,
  val studioSection: StudioSection = StudioSection.PEQ,
  val selectedIem: FrCurve = StarterLibrary.iems.first(),
  /** Last IEM the user picked anywhere, and the one picked per DAC key. */
  val chosenIem: String? = null,
  val deviceIems: Map<String, String> = emptyMap(),
  val iemPicker: IemPickerRequest? = null,
  val iemDatabase: List<IemEntry> = emptyList(),
  val iemDownload: IemDownload? = null,
  val selectedTarget: FrCurve = StarterLibrary.harmanInEar,
  val targetAdjustment: TargetAdjustment = TargetAdjustment(),
  val normalization: Normalization = Normalization(),
  val showMeasured: Boolean = true,
  val showTarget: Boolean = true,
  val showEqCurve: Boolean = true,
  val showDeltaFill: Boolean = true,
  val showChannelsLR: Boolean = false,
  val profileName: String = "Custom EQ",
  val bands: List<EqBand> = defaultStarterBands(),
  val preampDb: Double = 0.0,
  val autoPreamp: Boolean = true,
  val selectedBandIndex: Int? = 0,
  val easyEq: EasyEqState = EasyEqState(),
  val safety: SafetyAssessment = SafetyGuard.evaluate(defaultStarterBands(), 0.0, true),
  val pendingPushConfirmation: PendingPushConfirmation? = null,
  val tastePrompt: String = "",
  val tasteBusy: Boolean = false,
  val tastePresets: List<TastePreset> = emptyList(),
  val activeTastePresetId: String? = null,
  val tasteEngineLabel: String? = null,
  val tasteNote: String? = null,
  val onDeviceAiStatus: OnDeviceAiStatus = OnDeviceAiStatus.Unavailable("Checking…"),
  val aiConfig: AiConfig = AiConfig(),
  val aiConfigSaving: Boolean = false,
  val aiConfigError: String? = null,
  val audioState: AudioDemoState = AudioDemoState(),
  val demoToneHz: Double = 1000.0,
  val demoTrackName: String? = null,
  val linkState: HardwareLinkState = HardwareLinkState.Disconnected,
  val deviceScan: DeviceScan = DeviceScan(),
  val pendingModelPicker: DeviceDescriptor? = null,
  val deviceHistory: List<DeviceHistoryEntity> = emptyList(),
  val savedProfiles: List<SavedProfile> = emptyList(),
  val libraryCurves: List<LibraryCurve> = StarterLibrary.all.map { LibraryCurve(null, it) },
  val storageState: StorageState = StorageState.Closed,
  val autoEqConfig: AutoEqConfig = AutoEqConfig(),
  val autoEqRunning: Boolean = false,
  val autoEqSummary: String? = null,
  val exportModalProfile: EqProfile? = null,
  val importDialogOpen: Boolean = false,
  val eqReview: EqLoadReview? = null,
  val snackbar: String? = null,
  val lastSavedPresetEvent: SavedPresetEvent? = null,
  /** Incremented on discrete curve switches (AI Taste takes, AutoEQ, load, reset) to trigger graph morphing. */
  val curveMorphGeneration: Long = 0L,
) {
  val currentProfile: EqProfile
    get() = EqProfile(name = profileName, preamp = preampDb, bands = bands)

  val connectedSession: ConnectedDeviceSession?
    get() =
      when (val s = linkState) {
        is HardwareLinkState.Connected -> s.session
        is HardwareLinkState.Busy -> s.session
        else -> null
      }

  val level: ExperienceLevel
    get() = storedLevel ?: ExperienceLevel.DEFAULT

  /** The selected IEM, only when the user picked it for the linked DAC (or, with none linked, at all). */
  val confirmedIem: FrCurve?
    get() {
      val session = connectedSession
      val picked = if (session != null) deviceIems[session.device.key] else chosenIem
      return selectedIem.takeIf { it.displayName == picked }
    }

  val isDeviceBusy: Boolean
    get() = linkState is HardwareLinkState.Busy || linkState is HardwareLinkState.Connecting
}

fun defaultStarterBands(): List<EqBand> =
  listOf(
    EqBand(freq = 60.0, gain = 0.0, q = 0.71),
    EqBand(freq = 250.0, gain = 0.0, q = 1.0),
    EqBand(freq = 1000.0, gain = 0.0, q = 1.0),
    EqBand(freq = 3200.0, gain = 0.0, q = 1.4),
    EqBand(freq = 8000.0, gain = 0.0, q = 2.0),
  )

/** Platform capabilities injected by Android or Desktop host. */
data class PlatformHooks(
  val isDesktop: Boolean = false,
  val reduceMotion: Boolean = false,
  val requestBluetoothPermissions: () -> Unit = {},
  val requestLocalNetworkPermission: () -> Unit = {},
  val copyToClipboard: (String) -> Unit = {},
  val pickTextFile: (suspend () -> Pair<String, String>?)? = null,
  val pickWavFile: (suspend () -> Pair<String, ByteArray>?)? = null,
  val saveTextFile: (suspend (suggestedName: String, content: String) -> Boolean)? = null,
  /** Opens an installed sibling app; null opens its project page. */
  val openRelatedApp: ((RelatedAppItem) -> Unit)? = null,
)

fun recomputeSafety(state: StudioUiState): SafetyAssessment {
  val session = state.connectedSession
  val rawPreamp = if (state.autoPreamp) BiquadMath.autoPreamp(state.bands) else state.preampDb
  val rawEval =
    SafetyGuard.evaluate(
      bands = state.bands,
      preampDb = rawPreamp,
      autoPreampEnabled = state.autoPreamp,
      constraints = session?.constraints,
      experimentalDevice = session?.experimental == true,
      sendsPreamp = session?.sendsPreamp ?: true,
    )
  if (session == null) return rawEval
  // Also evaluate the EXACT hardware-fitted EqPushPlan that executePush sends (catching -12/-24 dB preamp floor & dropped cuts).
  val fittedPlan =
    io.github.raghavsatyadev.openeq.device.protocol.EqPushPlan.of(state.bands, rawPreamp, session.constraints)
  val planEval =
    SafetyGuard.evaluate(
      bands = fittedPlan.bands,
      preampDb = fittedPlan.preamp,
      autoPreampEnabled = state.autoPreamp,
      constraints = session.constraints,
      experimentalDevice = session.experimental,
      sendsPreamp = session.sendsPreamp,
    )
  val mergedFindings = (rawEval.findings + planEval.findings).distinctBy { it.title }
  val worst =
    when {
      mergedFindings.any { it.level == io.github.raghavsatyadev.openeq.dsp.SafetyLevel.Danger } ->
        io.github.raghavsatyadev.openeq.dsp.SafetyLevel.Danger
      mergedFindings.any { it.level == io.github.raghavsatyadev.openeq.dsp.SafetyLevel.Caution } ->
        io.github.raghavsatyadev.openeq.dsp.SafetyLevel.Caution
      else -> io.github.raghavsatyadev.openeq.dsp.SafetyLevel.Safe
    }
  return SafetyAssessment(
    level = worst,
    peakFilterBoostDb = maxOf(rawEval.peakFilterBoostDb, planEval.peakFilterBoostDb),
    netPeakDb = maxOf(rawEval.netPeakDb, planEval.netPeakDb),
    recommendedPreampDb = minOf(rawEval.recommendedPreampDb, planEval.recommendedPreampDb),
    findings = mergedFindings,
    hasHardBlock = rawEval.hasHardBlock || planEval.hasHardBlock,
  )
}
