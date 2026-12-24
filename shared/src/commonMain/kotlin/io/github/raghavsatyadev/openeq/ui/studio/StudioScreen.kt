package io.github.raghavsatyadev.openeq.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.ui.StudioSection
import io.github.raghavsatyadev.openeq.ui.StudioUiState
import io.github.raghavsatyadev.openeq.ui.components.FrequencyGraphCard
import io.github.raghavsatyadev.openeq.ui.components.SafetyBanner
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.ui.components.CurrentSoundCard
import io.github.raghavsatyadev.openeq.ui.library.CurrentIemRow
import io.github.raghavsatyadev.openeq.ui.sections
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Adaptive Studio screen: single column on phones (<840dp), 58%/42% split desk on Desktop/tablets. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
  state: StudioUiState,
  canPickWav: Boolean,
  onSelectSection: (StudioSection) -> Unit,
  onSelectBand: (Int?) -> Unit,
  onDragBand: (Int, Double, Double) -> Unit,
  onUpdateBand: (Int, (io.github.raghavsatyadev.openeq.dsp.EqBand) -> io.github.raghavsatyadev.openeq.dsp.EqBand) -> Unit,
  onAddBand: () -> Unit,
  onRemoveBand: (Int) -> Unit,
  onAutoPreamp: (Boolean) -> Unit,
  onPreamp: (Double) -> Unit,
  onApplySafePreamp: () -> Unit,
  onResetFlat: () -> Unit,
  onUpdateEasyEq: (io.github.raghavsatyadev.openeq.dsp.EasyEqState) -> Unit,
  onTastePrompt: (String) -> Unit,
  onGenerateTaste: (String?) -> Unit,
  onSelectTastePreset: (io.github.raghavsatyadev.openeq.ai.TastePreset) -> Unit,
  onOpenAiSettings: () -> Unit,
  onTargetAdjustment: (io.github.raghavsatyadev.openeq.dsp.TargetAdjustment) -> Unit,
  onCycleNormalization: () -> Unit = {},
  onOpenCurvePicker: () -> Unit = {},
  onAutoEqConfig: (io.github.raghavsatyadev.openeq.dsp.AutoEqConfig) -> Unit,
  onRunAutoEq: () -> Unit,
  onToggleOverlay: (Boolean?, Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
  onTogglePink: () -> Unit,
  onToggleTone: () -> Unit,
  onToggleSweep: () -> Unit,
  onToggleTrack: () -> Unit,
  onPickWav: () -> Unit,
  onToneHz: (Double) -> Unit,
  onDemoEqEnabled: (Boolean) -> Unit,
  onDemoVolume: (Double) -> Unit,
  onStopDemo: () -> Unit,
  onSaveProfile: () -> Unit,
  onOpenExport: () -> Unit,
  onPushToDevice: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenImport: () -> Unit = {},
  onChangeIem: () -> Unit = {},
) {
  val dark = state.theme.isDark
  val session = state.connectedSession
  val allowedTypes = session?.constraints?.types ?: setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ, FilterType.LPF, FilterType.HPF, FilterType.NO)
  val minGain = session?.constraints?.minGain ?: -12.0
  val maxGain = session?.constraints?.maxGain ?: 12.0
  val minQ = session?.constraints?.minQ ?: 0.1
  val maxQ = session?.constraints?.maxQ ?: 15.0
  val sendsPreamp = session?.sendsPreamp ?: true

  val beginner = state.level == ExperienceLevel.BEGINNER
  val sections = state.level.sections

  val graphHero: @Composable (Boolean) -> Unit = { compact ->
    if (beginner) CurrentSoundCard(state.profileName, state.bands)
    else FrequencyGraphCard(
      iem = state.selectedIem,
      target = state.selectedTarget,
      targetAdjustment = state.targetAdjustment,
      normalization = state.normalization,
      bands = state.bands,
      preampDb = state.preampDb,
      minGain = minGain,
      maxGain = maxGain,
      selectedBandIndex = state.selectedBandIndex,
      showMeasured = state.showMeasured,
      showTarget = state.showTarget,
      showEqCurve = state.showEqCurve,
      showDeltaFill = state.showDeltaFill,
      showChannelsLR = state.showChannelsLR,
      liveSweepHz = state.audioState.freq,
      darkTheme = dark,
      compact = compact,
      onSelectBand = onSelectBand,
      onDragBand = onDragBand,
      onToggleOverlay = onToggleOverlay,
      onCycleNormalization = onCycleNormalization,
      onOpenCurvePicker = onOpenCurvePicker,
    )
  }

  val demoCard: @Composable () -> Unit = {
    AudioDemoCard(
      audioState = state.audioState,
      toneHz = state.demoToneHz,
      trackName = state.demoTrackName,
      canPickWav = canPickWav,
      onTogglePink = onTogglePink,
      onToggleTone = onToggleTone,
      onToggleSweep = onToggleSweep,
      onToggleTrack = onToggleTrack,
      onPickWav = onPickWav,
      onToneHzChange = onToneHz,
      onEqEnabledChange = onDemoEqEnabled,
      onVolumeChange = onDemoVolume,
      onStop = onStopDemo,
    )
  }

  val controlsColumn: @Composable (Modifier) -> Unit = { colMod ->
    Column(colMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val actionPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (session != null) {
          Button(onClick = onPushToDevice, enabled = !state.isDeviceBusy, contentPadding = actionPadding) {
            Icon(OpenEqIcons.Upload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Push to ${session.device.name.take(16)}", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
        FilledTonalButton(onClick = onSaveProfile, contentPadding = actionPadding) {
          Icon(OpenEqIcons.Save, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Save", maxLines = 1, softWrap = false)
        }
        FilledTonalButton(onClick = onOpenImport, contentPadding = actionPadding) {
          Icon(OpenEqIcons.FileOpen, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text(if (beginner) "Import EQ profile" else "Import", maxLines = 1, softWrap = false)
        }
        FilledTonalButton(onClick = onOpenExport, contentPadding = actionPadding) {
          Icon(OpenEqIcons.Share, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Export", maxLines = 1, softWrap = false)
        }
      }

      CurrentIemRow(state.confirmedIem, onChangeIem)

      if (sections.size > 1) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          sections.forEachIndexed { idx, sec ->
            SegmentedButton(
              selected = state.studioSection == sec,
              onClick = { onSelectSection(sec) },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = sections.size),
            ) {
              Text(sec.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      when (state.studioSection) {
        StudioSection.PEQ ->
          PeqEditorPanel(
            bands = state.bands,
            selectedBandIndex = state.selectedBandIndex,
            preampDb = state.preampDb,
            autoPreamp = state.autoPreamp,
            sendsPreamp = sendsPreamp,
            allowedTypes = allowedTypes,
            minGain = minGain,
            maxGain = maxGain,
            minQ = minQ,
            maxQ = maxQ,
            onSelectBand = { onSelectBand(it) },
            onUpdateBand = onUpdateBand,
            onAddBand = onAddBand,
            onRemoveBand = onRemoveBand,
            onAutoPreampChange = onAutoPreamp,
            onPreampChange = onPreamp,
            onResetFlat = onResetFlat,
          )
        StudioSection.EASY_EQ ->
          EasyEqPanel(easyEq = state.easyEq, onUpdate = onUpdateEasyEq)
        StudioSection.AI_TASTE ->
          TasteTunerPanel(
            prompt = state.tastePrompt,
            busy = state.tasteBusy,
            presets = state.tastePresets,
            activePresetId = state.activeTastePresetId,
            engineLabel = state.tasteEngineLabel,
            note = state.tasteNote,
            onDeviceStatus = state.onDeviceAiStatus,
            isDeviceLinked = session != null,
            isDeviceBusy = state.isDeviceBusy,
            onPromptChange = onTastePrompt,
            onGenerate = onGenerateTaste,
            onSelectPreset = onSelectTastePreset,
            onSavePreset = onSaveProfile,
            onPushPreset = onPushToDevice,
            onOpenAiSettings = onOpenAiSettings,
          )
        StudioSection.AUTO_EQ ->
          AutoEqPanel(
            iem = state.confirmedIem,
            target = state.selectedTarget,
            targetAdjustment = state.targetAdjustment,
            config = state.autoEqConfig,
            running = state.autoEqRunning,
            summary = state.autoEqSummary,
            onTargetAdjustment = onTargetAdjustment,
            onConfigChange = onAutoEqConfig,
            onRunAutoEq = onRunAutoEq,
          )
      }
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWide = maxWidth >= 840.dp
    if (isWide) {
      Row(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Column(Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          graphHero(false)
          SafetyBanner(state.safety, dark, onApplySafePreamp)
          demoCard()
        }
        controlsColumn(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()))
      }
    } else {
      // Unified phone scroll: graph scrolls cleanly with the page so presets & sliders get full height.
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        graphHero(true)
        SafetyBanner(state.safety, dark, onApplySafePreamp)
        controlsColumn(Modifier.fillMaxWidth())
        demoCard()
      }
    }
  }
}

@Preview(name = "Studio Phone Light", widthDp = 412, heightDp = 880)
@Composable
private fun StudioPhonePreview() =
  OpenEqPreview(dark = false) {
    StudioScreen(
      state = StudioUiState(),
      canPickWav = true,
      onSelectSection = {},
      onSelectBand = {},
      onDragBand = { _, _, _ -> },
      onUpdateBand = { _, _ -> },
      onAddBand = {},
      onRemoveBand = {},
      onAutoPreamp = {},
      onPreamp = {},
      onApplySafePreamp = {},
      onResetFlat = {},
      onUpdateEasyEq = {},
      onTastePrompt = {},
      onGenerateTaste = {},
      onSelectTastePreset = {},
      onOpenAiSettings = {},
      onTargetAdjustment = {},
      onAutoEqConfig = {},
      onRunAutoEq = {},
      onToggleOverlay = { _, _, _, _, _ -> },
      onTogglePink = {},
      onToggleTone = {},
      onToggleSweep = {},
      onToggleTrack = {},
      onPickWav = {},
      onToneHz = {},
      onDemoEqEnabled = {},
      onDemoVolume = {},
      onStopDemo = {},
      onSaveProfile = {},
      onOpenExport = {},
      onPushToDevice = {},
    )
  }

@Preview(name = "Studio Beginner Light", widthDp = 412, heightDp = 880)
@Composable
private fun StudioBeginnerPreview() =
  OpenEqPreview(dark = false) {
    StudioScreen(
      state = StudioUiState(storedLevel = ExperienceLevel.BEGINNER, studioSection = StudioSection.AI_TASTE),
      canPickWav = true,
      onSelectSection = {},
      onSelectBand = {},
      onDragBand = { _, _, _ -> },
      onUpdateBand = { _, _ -> },
      onAddBand = {},
      onRemoveBand = {},
      onAutoPreamp = {},
      onPreamp = {},
      onApplySafePreamp = {},
      onResetFlat = {},
      onUpdateEasyEq = {},
      onTastePrompt = {},
      onGenerateTaste = {},
      onSelectTastePreset = {},
      onOpenAiSettings = {},
      onTargetAdjustment = {},
      onAutoEqConfig = {},
      onRunAutoEq = {},
      onToggleOverlay = { _, _, _, _, _ -> },
      onTogglePink = {},
      onToggleTone = {},
      onToggleSweep = {},
      onToggleTrack = {},
      onPickWav = {},
      onToneHz = {},
      onDemoEqEnabled = {},
      onDemoVolume = {},
      onStopDemo = {},
      onSaveProfile = {},
      onOpenExport = {},
      onPushToDevice = {},
    )
  }

@Preview(name = "Studio Desktop Dark", widthDp = 1200, heightDp = 800)
@Composable
private fun StudioDesktopDarkPreview() =
  OpenEqPreview(dark = true) {
    StudioScreen(
      state = StudioUiState(theme = io.github.raghavsatyadev.appkit.theme.AppThemeMode.DARK, studioSection = StudioSection.AI_TASTE),
      canPickWav = true,
      onSelectSection = {},
      onSelectBand = {},
      onDragBand = { _, _, _ -> },
      onUpdateBand = { _, _ -> },
      onAddBand = {},
      onRemoveBand = {},
      onAutoPreamp = {},
      onPreamp = {},
      onApplySafePreamp = {},
      onResetFlat = {},
      onUpdateEasyEq = {},
      onTastePrompt = {},
      onGenerateTaste = {},
      onSelectTastePreset = {},
      onOpenAiSettings = {},
      onTargetAdjustment = {},
      onAutoEqConfig = {},
      onRunAutoEq = {},
      onToggleOverlay = { _, _, _, _, _ -> },
      onTogglePink = {},
      onToggleTone = {},
      onToggleSweep = {},
      onToggleTrack = {},
      onPickWav = {},
      onToneHz = {},
      onDemoEqEnabled = {},
      onDemoVolume = {},
      onStopDemo = {},
      onSaveProfile = {},
      onOpenExport = {},
      onPushToDevice = {},
    )
  }
