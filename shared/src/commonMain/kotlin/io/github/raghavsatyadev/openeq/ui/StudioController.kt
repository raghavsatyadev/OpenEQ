package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.OpenEqServices
import io.github.raghavsatyadev.openeq.ai.AiConfig
import io.github.raghavsatyadev.openeq.ai.TastePreset
import io.github.raghavsatyadev.openeq.ai.toAiConfig
import io.github.raghavsatyadev.openeq.ai.toEntity
import io.github.raghavsatyadev.openeq.audio.AudioSource
import io.github.raghavsatyadev.openeq.audio.WavClip
import io.github.raghavsatyadev.openeq.data.ExperienceLevel
import io.github.raghavsatyadev.openeq.data.IemEntry
import io.github.raghavsatyadev.openeq.data.ProfileSource
import io.github.raghavsatyadev.openeq.data.SavedProfile
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.HardwareLinkState
import io.github.raghavsatyadev.openeq.dsp.AutoEqConfig
import io.github.raghavsatyadev.openeq.dsp.AutoEqSolver
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EasyEqMapper
import io.github.raghavsatyadev.openeq.dsp.EasyEqState
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.EqFormatCodec
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.FrMath
import io.github.raghavsatyadev.openeq.dsp.ImportedContent
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.TargetAdjustment
import io.github.raghavsatyadev.openeq.dsp.formatDecimal
import io.github.raghavsatyadev.openeq.dsp.roundTo
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Orchestrates studio editing, safety evaluation, AI Taste tuning, audio demo, and library state. */
class StudioController(
  private val services: OpenEqServices,
  private val scope: CoroutineScope,
) {
  private val _state =
    MutableStateFlow(
      StudioUiState(
        theme = services.prefs.theme.value,
        onboardingComplete = services.prefs.onboardingComplete.value,
        normalization = services.prefs.normalization.value,
        storedLevel = services.prefs.experienceLevel.value,
        studioSection = (services.prefs.experienceLevel.value ?: ExperienceLevel.DEFAULT).sections.first(),
      ),
    )
  val state: StateFlow<StudioUiState> = _state.asStateFlow()

  private val hardware =
    StudioHardwareBridge(services, scope, _state, ::syncAudioEq, ::resetEqFlat, ::toast)

  private val iemChoice = IemChoiceBridge(services, scope, _state, ::solveAutoEq)
  private val eqLoads = EqLoadBridge(services.prefs, _state, ::syncAudioEq)

  private var autoEqJob: Job? = null
  private var tasteJob: Job? = null
  private var loadedClip: WavClip? = null

  init {
    eqLoads.restoreLast()
    scope.launch { eqLoads.keepLast() }
    scope.launch { services.prefs.theme.collect { t -> _state.update { it.copy(theme = t) } } }
    scope.launch { services.prefs.onboardingComplete.collect { done -> _state.update { it.copy(onboardingComplete = done) } } }
    scope.launch { services.prefs.normalization.collect { n -> _state.update { it.copy(normalization = n) } } }
    scope.launch { services.prefs.selectedIem.collect { v -> _state.update { it.copy(chosenIem = v) } } }
    scope.launch { services.prefs.deviceIems.collect { v -> _state.update { it.copy(deviceIems = v) } } }
    scope.launch { services.audio.state.collect { a -> _state.update { it.copy(audioState = a) } } }
    scope.launch { services.link.finder.state.collect { scan -> _state.update { it.copy(deviceScan = scan) } } }
    scope.launch { services.repository.storage.collect { st -> _state.update { it.copy(storageState = st) } } }
    scope.launch { services.repository.profiles.collect { list -> _state.update { it.copy(savedProfiles = list) } } }
    scope.launch { services.repository.deviceHistory.collect { list -> _state.update { it.copy(deviceHistory = list) } } }
    scope.launch { services.repository.aiSettings.collect { ent -> _state.update { it.copy(aiConfig = ent.toAiConfig()) } } }
    scope.launch {
      services.repository.curves.collect { list ->
        _state.update { cur ->
          val wantedIem = services.prefs.selectedIem.value
          val wantedTarget = services.prefs.selectedTarget.value
          val iem = list.firstOrNull { !it.curve.isTarget && it.curve.displayName == wantedIem }?.curve ?: cur.selectedIem
          val target = list.firstOrNull { it.curve.isTarget && it.curve.name == wantedTarget }?.curve ?: cur.selectedTarget
          cur.copy(libraryCurves = list, selectedIem = iem, selectedTarget = target)
        }
      }
    }
    scope.launch {
      services.link.state.collect { link ->
        val previousKey = _state.value.connectedSession?.device?.key
        val pulledBands = (link as? HardwareLinkState.Connected)?.session?.bands
        _state.update { cur ->
          val loadFromDevice =
            cur.connectedSession?.device?.key != (link as? HardwareLinkState.Connected)?.session?.device?.key &&
              link is HardwareLinkState.Connected &&
              !pulledBands.isNullOrEmpty()
          val next =
            if (loadFromDevice) {
              cur.copy(linkState = link).withDeviceEq(link.session, pulledBands!!)
            } else {
              cur.copy(linkState = link)
            }
          next.copy(safety = recomputeSafety(next))
        }
        val session = _state.value.connectedSession
        if (session == null) iemChoice.onDeviceUnlinked()
        else if (session.device.key != previousKey) iemChoice.onDeviceLinked(session)
        syncAudioEq()
      }
    }
    scope.launch {
      val aiStatus = withContext(Dispatchers.Default) { services.tasteTuner.onDeviceStatus() }
      _state.update { it.copy(onDeviceAiStatus = aiStatus) }
    }
  }

  fun setTheme(mode: AppThemeMode) = services.prefs.setTheme(mode)
  fun completeOnboarding(level: ExperienceLevel?) {
    level?.let(::setExperienceLevel)
    services.prefs.setOnboardingComplete(true)
  }

  /** Opens the level's own section, so the change is visible right away. */
  fun setExperienceLevel(level: ExperienceLevel) {
    services.prefs.setExperienceLevel(level)
    _state.update { it.copy(storedLevel = level, studioSection = level.sections.first()) }
  }

  fun rerunOnboarding() = services.prefs.setOnboardingComplete(false)
  fun setDestination(dest: MainDestination) = _state.update { it.copy(activeDestination = dest) }
  fun setStudioSection(section: StudioSection) = _state.update { it.copy(studioSection = section) }
  fun clearSnackbar() = _state.update { it.copy(snackbar = null) }
  fun clearSavedPresetEvent() = _state.update { it.copy(lastSavedPresetEvent = null) }
  fun openExportModal() = _state.update { it.copy(exportModalProfile = it.currentProfile) }
  fun closeExportModal() = _state.update { it.copy(exportModalProfile = null) }
  fun setImportDialog(open: Boolean) = _state.update { it.copy(importDialogOpen = open) }

  fun selectIem(curve: FrCurve) = iemChoice.select(curve)
  fun downloadIem(entry: IemEntry) = iemChoice.download(entry)
  fun openIemPicker() = iemChoice.open(IemPickerReason.Change)
  fun dismissIemPicker() = iemChoice.dismiss()
  fun markIemNotListed() = iemChoice.markNotListed()

  fun selectTarget(curve: FrCurve) {
    services.prefs.setSelectedTarget(curve.name)
    _state.update { it.copy(selectedTarget = curve) }
  }

  fun setTargetAdjustment(adj: TargetAdjustment) = _state.update { it.copy(targetAdjustment = adj) }
  fun setNormalization(norm: Normalization) = services.prefs.setNormalization(norm)

  fun toggleGraphOverlay(measured: Boolean? = null, target: Boolean? = null, eq: Boolean? = null, delta: Boolean? = null, lr: Boolean? = null) =
    _state.update {
      it.copy(
        showMeasured = measured ?: it.showMeasured,
        showTarget = target ?: it.showTarget,
        showEqCurve = eq ?: it.showEqCurve,
        showDeltaFill = delta ?: it.showDeltaFill,
        showChannelsLR = lr ?: it.showChannelsLR,
      )
    }

  fun selectBand(index: Int?) = _state.update { it.copy(selectedBandIndex = index) }

  fun updateBand(index: Int, transform: (EqBand) -> EqBand) = mutateBands { list ->
    if (index !in list.indices) list
    else list.toMutableList().also { it[index] = transform(it[index]) }
  }

  fun addBand() {
    val maxBands = _state.value.connectedSession?.constraints?.maxFilters ?: 20
    if (_state.value.bands.size >= maxBands) {
      toast("Hardware limit reached ($maxBands bands)")
      return
    }
    mutateBands { list ->
      val nextFreq =
        listOf(80.0, 200.0, 500.0, 1500.0, 4000.0, 6500.0, 10_000.0)
          .firstOrNull { candidate -> list.none { abs(it.freq - candidate) < candidate * 0.25 } }
          ?: 1000.0
      list + EqBand(FilterType.PK, nextFreq, 0.0, 1.4, true)
    }
    _state.update { it.copy(selectedBandIndex = it.bands.lastIndex) }
  }

  fun removeBand(index: Int) = mutateBands { list ->
    if (index !in list.indices || list.size <= 1) list else list.filterIndexed { i, _ -> i != index }
  }

  fun resetEqFlat() {
    mutateBands { defaultStarterBands() }
    _state.update { it.copy(easyEq = EasyEqState(), activeTastePresetId = null, profileName = "Flat EQ", curveMorphGeneration = it.curveMorphGeneration + 1) }
  }

  fun setAutoPreamp(enabled: Boolean) {
    _state.update { cur ->
      val preamp = if (enabled) BiquadMath.autoPreamp(cur.bands) else cur.preampDb
      val next = cur.copy(autoPreamp = enabled, preampDb = preamp)
      next.copy(safety = recomputeSafety(next))
    }
    syncAudioEq()
  }

  fun setPreamp(db: Double) {
    val clamped = db.coerceIn(-24.0, 0.0)
    _state.update { cur ->
      val next = cur.copy(autoPreamp = false, preampDb = clamped)
      next.copy(safety = recomputeSafety(next))
    }
    syncAudioEq()
  }

  fun applySafePreamp() = setAutoPreamp(true)

  fun updateEasyEq(nextEasy: EasyEqState) {
    val session = _state.value.connectedSession
    val types = session?.constraints?.types ?: setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ)
    val maxBands = session?.constraints?.maxFilters ?: 10
    val bands = EasyEqMapper.toBands(nextEasy, types, maxBands).ifEmpty { defaultStarterBands() }
    _state.update { cur ->
      val preamp = if (cur.autoPreamp) BiquadMath.autoPreamp(bands) else cur.preampDb
      val next = cur.copy(easyEq = nextEasy, bands = bands, preampDb = preamp, activeTastePresetId = null, selectedBandIndex = bands.indices.firstOrNull())
      next.copy(safety = recomputeSafety(next))
    }
    syncAudioEq()
  }

  fun setTastePrompt(text: String) = _state.update { it.copy(tastePrompt = text) }

  fun generateTastePresets(overridePrompt: String? = null) {
    val prompt = (overridePrompt ?: _state.value.tastePrompt).trim()
    if (overridePrompt != null) _state.update { it.copy(tastePrompt = prompt) }
    tasteJob?.cancel()
    tasteJob =
      scope.launch {
        _state.update { it.copy(tasteBusy = true, tasteNote = null) }
        val cur = _state.value
        val session = cur.connectedSession
        val result =
          withContext(Dispatchers.Default) {
            services.tasteTuner.generate(
              prompt = prompt,
              iemName = cur.confirmedIem?.displayName,
              config = cur.aiConfig,
              constraints = session?.constraints,
              experimentalDevice = session?.experimental == true,
              sendsPreamp = session?.sendsPreamp ?: true,
            )
          }
        _state.update {
          it.copy(
            tasteBusy = false,
            tastePresets = result.presets,
            tasteEngineLabel = result.engineLabel,
            tasteNote = result.note,
          )
        }
        (result.presets.getOrNull(1) ?: result.presets.firstOrNull())?.let(::applyTastePreset)
      }
  }

  fun applyTastePreset(preset: TastePreset) {
    _state.update { cur ->
      val next =
        cur.copy(
          profileName = preset.title,
          bands = preset.bands.ifEmpty { defaultStarterBands() },
          preampDb = preset.preamp,
          autoPreamp = true,
          easyEq = EasyEqState(),
          activeTastePresetId = preset.id,
          selectedBandIndex = preset.bands.indices.firstOrNull(),
          curveMorphGeneration = cur.curveMorphGeneration + 1,
        )
      next.copy(safety = recomputeSafety(next))
    }
    syncAudioEq()
  }

  fun saveAiConfig(config: AiConfig) {
    if (_state.value.aiConfigSaving) return
    val verify = config.needsRemoteVerification
    scope.launch {
      _state.update { it.copy(aiConfigSaving = true, aiConfigError = null) }
      val error = if (verify) services.tasteTuner.verifyRemote(config) else null
      if (error != null) {
        _state.update { it.copy(aiConfigSaving = false, aiConfigError = error) }
        return@launch
      }
      runCatching { services.repository.saveAiSettings(config.toEntity()) }
        .onSuccess {
          _state.update { it.copy(aiConfigSaving = false, aiConfigError = null) }
          toast(if (verify) "AI settings verified and saved" else "AI settings saved")
        }
        .onFailure { err ->
          _state.update { it.copy(aiConfigSaving = false, aiConfigError = err.message ?: "Could not save AI settings") }
        }
    }
  }

  fun updateAutoEqConfig(config: AutoEqConfig) = _state.update { it.copy(autoEqConfig = config) }

  fun runAutoEq() = iemChoice.runAutoEq()

  private fun solveAutoEq() {
    autoEqJob?.cancel()
    autoEqJob =
      scope.launch {
        _state.update { it.copy(autoEqRunning = true, autoEqSummary = null) }
        val cur = _state.value
        val session = cur.connectedSession
        val effectiveConfig =
          if (session != null) {
            cur.autoEqConfig.copy(
              maxBands = cur.autoEqConfig.maxBands.coerceAtMost(session.constraints.maxFilters),
              minGain = session.constraints.minGain,
              maxGain = session.constraints.maxGain,
              minQ = session.constraints.minQ.coerceAtLeast(0.3),
              maxQ = session.constraints.maxQ.coerceAtMost(6.0),
              filterTypes = session.constraints.types,
              normalization = cur.normalization,
            )
          } else {
            cur.autoEqConfig.copy(normalization = cur.normalization)
          }
        val adjustedTarget = FrMath.adjustTarget(cur.selectedTarget, cur.targetAdjustment)
        val result = withContext(Dispatchers.Default) { AutoEqSolver.solve(cur.selectedIem, adjustedTarget, effectiveConfig) }
        _state.update { state ->
          val next =
            state.copy(
              autoEqRunning = false,
              autoEqSummary =
                "Matched target within ${formatDecimal(result.errorAfter, 2)} dB (was ${formatDecimal(result.errorBefore, 2)} dB off · ${result.profile.bands.size} bands)",
              profileName = result.profile.name,
              bands = result.profile.bands.ifEmpty { defaultStarterBands() },
              preampDb = result.profile.preamp,
              autoPreamp = true,
              easyEq = EasyEqState(),
              activeTastePresetId = null,
              selectedBandIndex = result.profile.bands.indices.firstOrNull(),
              curveMorphGeneration = state.curveMorphGeneration + 1,
            )
          next.copy(safety = recomputeSafety(next))
        }
        syncAudioEq()
      }
  }

  // Hardware delegation
  fun scanDevices(includeBle: Boolean = false) = hardware.scanDevices(includeBle)
  fun onDeviceTapped(device: DeviceDescriptor) = hardware.onDeviceTapped(device)
  fun dismissModelPicker() = hardware.dismissModelPicker()
  fun connectDevice(device: DeviceDescriptor, modelName: String?) = hardware.connectDevice(device, modelName)
  fun connectNetworkDevice(address: String, modelName: String) = hardware.connectNetworkDevice(address, modelName)
  fun disconnectDevice() = hardware.disconnectDevice()
  fun pullFromDevice() = hardware.pullFromDevice()
  fun requestPushToDevice(slot: Int? = null, activate: Boolean = true) = hardware.requestPushToDevice(slot, activate)
  fun dismissPushConfirmation() = hardware.dismissPushConfirmation()
  fun confirmDangerousPush() = hardware.confirmDangerousPush()
  fun restoreDeviceOriginal() = hardware.restoreDeviceOriginal()
  fun resetDeviceFlat() = hardware.resetDeviceFlat()
  fun selectDeviceSlot(slot: Int) = hardware.selectDeviceSlot(slot)
  fun updateDeviceExtra(change: ExtraChange) = hardware.updateDeviceExtra(change)

  // Audio demo
  fun togglePinkNoise() = toggleDemo(AudioSource.PinkNoise)
  fun toggleTone() = toggleDemo(AudioSource.Tone(_state.value.demoToneHz))
  fun toggleSweep() = toggleDemo(AudioSource.Sweep())
  fun toggleLoadedTrack() { loadedClip?.let { toggleDemo(AudioSource.Track(it)) } }
  fun setDemoToneHz(hz: Double) {
    val clamped = hz.coerceIn(20.0, 20_000.0)
    _state.update { it.copy(demoToneHz = clamped) }
    if (_state.value.audioState.playing is AudioSource.Tone) services.audio.play(AudioSource.Tone(clamped))
  }
  fun setDemoEqEnabled(enabled: Boolean) = services.audio.setEqEnabled(enabled)
  fun setDemoVolume(volume: Double) = services.audio.setVolume(volume)
  fun stopDemo() = services.audio.stop()

  fun loadWavTrack(name: String, bytes: ByteArray) {
    scope.launch {
      val parsed = withContext(Dispatchers.Default) { runCatching { WavClip.parse(name, bytes) }.getOrNull() }
      if (parsed == null) {
        toast("Could not read WAV file (uncompressed PCM/Float WAV supported)")
      } else {
        loadedClip = parsed
        _state.update { it.copy(demoTrackName = name) }
        services.audio.play(AudioSource.Track(parsed))
      }
    }
  }

  private fun toggleDemo(source: AudioSource) {
    if (_state.value.audioState.playing?.let { it::class == source::class } == true) services.audio.stop()
    else { syncAudioEq(); services.audio.play(source) }
  }

  // Library, import & deep links
  fun retryOpenStorage() { scope.launch { services.repository.open() } }

  fun saveCurrentProfile(customName: String? = null) {
    val cur = _state.value
    val finalName = customName?.trim()?.ifBlank { null } ?: cur.profileName.ifBlank { "Custom EQ" }
    if (customName != null) _state.update { it.copy(profileName = finalName) }
    val profileToSave = cur.currentProfile.copy(name = finalName)
    val source = if (cur.activeTastePresetId != null) ProfileSource.Taste else ProfileSource.Manual
    scope.launch {
      runCatching { services.repository.saveProfile(profileToSave, source, cur.confirmedIem?.displayName, cur.selectedTarget.name) }
        .onSuccess { savedId ->
          _state.update { it.copy(lastSavedPresetEvent = SavedPresetEvent(savedId, finalName, profileToSave.bands), snackbar = "Saved \"$finalName\"") }
        }
        .onFailure { toast(it.message ?: "Could not save profile") }
    }
  }

  fun loadSavedProfile(saved: SavedProfile) = eqLoads.load(saved.profile, "Loaded \"${saved.profile.name}\"")
  fun toggleFavorite(id: Long, favorite: Boolean) { scope.launch { runCatching { services.repository.setFavorite(id, favorite) } } }
  fun deleteSavedProfile(id: Long) { scope.launch { runCatching { services.repository.deleteProfile(id) } } }
  fun deleteImportedCurve(id: Long) {
    val deleted = _state.value.libraryCurves.firstOrNull { it.id == id }?.curve ?: return
    scope.launch {
      runCatching { services.repository.deleteCurve(id) }.onSuccess {
        if (!deleted.isTarget && _state.value.selectedIem.displayName == deleted.displayName)
          selectIem(io.github.raghavsatyadev.openeq.dsp.StarterLibrary.iems.first())
        else if (deleted.isTarget && _state.value.selectedTarget.name == deleted.name)
          selectTarget(io.github.raghavsatyadev.openeq.dsp.StarterLibrary.harmanInEar)
      }
    }
  }

  fun importText(text: String, fallbackName: String = "Imported") {
    val name = fallbackName.replace(Regex("\\.(txt|json|csv)$", RegexOption.IGNORE_CASE), "")
    scope.launch {
      when (val parsed = withContext(Dispatchers.Default) { EqFormatCodec.import(text, name) }) {
        is ImportedContent.Profiles -> {
          val first = parsed.items.first().profile
          eqLoads.load(first, "Imported EQ \"${first.name}\"")
          runCatching { services.repository.saveProfile(first, ProfileSource.Import) }
        }
        is ImportedContent.GraphicEq -> {
          val fitted = withContext(Dispatchers.Default) { EqFormatCodec.fitGraphicEq(parsed) }
          val note =
            "The file has ${parsed.curve.size} graphic EQ points. OpenEQ turned them into ${fitted.profile.bands.size} bands " +
              "that follow it within ${formatDecimal(fitted.errorAfter, 1)} dB on average."
          eqLoads.load(fitted.profile, "Imported EQ \"${parsed.name}\"", note)
          runCatching { services.repository.saveProfile(fitted.profile, ProfileSource.Import) }
        }
        is ImportedContent.Measurement -> {
          runCatching { services.repository.saveCurve(parsed.curve) }
          if (parsed.curve.isTarget) selectTarget(parsed.curve) else selectIem(parsed.curve)
          toast("Imported FR curve \"${parsed.curve.displayName}\"")
        }
        is ImportedContent.Unknown -> toast(parsed.reason)
      }
      _state.update { it.copy(importDialogOpen = false) }
    }
  }

  fun handleDeepLink(uri: String) {
    val parsed = EqFormatCodec.parseShareLink(uri) ?: return toast(EqFormatCodec.BROKEN_LINK)
    eqLoads.load(parsed.profile, "Opened shared EQ \"${parsed.profile.name.ifBlank { "Shared EQ" }}\"")
  }

  fun dismissEqReview() = eqLoads.dismiss()
  fun undoEqLoad() = eqLoads.undo()

  fun handleUsbAttached() = scanDevices(includeBle = false)

  private fun mutateBands(transform: (List<EqBand>) -> List<EqBand>) {
    _state.update { cur ->
      val updated = transform(cur.bands)
      val preamp = if (cur.autoPreamp) BiquadMath.autoPreamp(updated) else cur.preampDb
      val next = cur.copy(bands = updated, preampDb = preamp, activeTastePresetId = null)
      next.copy(safety = recomputeSafety(next))
    }
    syncAudioEq()
  }

  private fun syncAudioEq() {
    val cur = _state.value
    val preamp = if (cur.autoPreamp) BiquadMath.autoPreamp(cur.bands) else cur.preampDb
    services.audio.setEq(cur.bands, preamp)
  }

  fun showToast(message: String) = toast(message)

  private fun toast(message: String) = _state.update { it.copy(snackbar = message) }
}
