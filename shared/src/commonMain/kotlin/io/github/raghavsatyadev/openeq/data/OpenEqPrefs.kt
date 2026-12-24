package io.github.raghavsatyadev.openeq.data

import com.russhwolf.settings.Settings
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.openeq.dsp.Normalization
import io.github.raghavsatyadev.openeq.dsp.NormalizeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Small app settings. Saved profiles and curves live in the encrypted database; only the EQ last in
 * use is kept here, so Studio can show it in its first frame.
 */
class OpenEqPrefs(
  private val settings: Settings,
  defaultTheme: AppThemeMode = AppThemeMode.LIGHT,
) {
  private val _theme =
    MutableStateFlow(AppThemeMode.fromStorage(settings.getStringOrNull(THEME), defaultTheme))
  val theme: StateFlow<AppThemeMode> = _theme.asStateFlow()

  fun setTheme(mode: AppThemeMode) {
    settings.putString(THEME, mode.toStorage())
    _theme.value = mode
  }

  private val _onboardingComplete = MutableStateFlow(settings.getBoolean(ONBOARDING, false))
  val onboardingComplete: StateFlow<Boolean> = _onboardingComplete.asStateFlow()

  fun setOnboardingComplete(complete: Boolean) {
    settings.putBoolean(ONBOARDING, complete)
    _onboardingComplete.value = complete
  }

  private val _experienceLevel =
    MutableStateFlow(ExperienceLevel.fromStorage(settings.getStringOrNull(EXPERIENCE)))

  /** Null until the user answers in onboarding or Settings. */
  val experienceLevel: StateFlow<ExperienceLevel?> = _experienceLevel.asStateFlow()

  fun setExperienceLevel(level: ExperienceLevel) {
    settings.putString(EXPERIENCE, level.name)
    _experienceLevel.value = level
  }

  private val _normalization = MutableStateFlow(readNormalization())
  val normalization: StateFlow<Normalization> = _normalization.asStateFlow()

  fun setNormalization(value: Normalization) {
    settings.putString(NORMALIZE_MODE, value.mode.name)
    settings.putDouble(NORMALIZE_FREQ, value.freq)
    settings.putDouble(NORMALIZE_DB, value.db)
    _normalization.value = value
  }

  private val _selectedIem = MutableStateFlow(settings.getStringOrNull(SELECTED_IEM))

  /** Display name of the last selected IEM curve. */
  val selectedIem: StateFlow<String?> = _selectedIem.asStateFlow()

  fun setSelectedIem(name: String?) = putOrRemove(SELECTED_IEM, name, _selectedIem)

  private val _deviceIems =
    MutableStateFlow(
      runCatching { Json.decodeFromString(iemMap, settings.getString(DEVICE_IEMS, "{}")) }.getOrDefault(emptyMap()),
    )

  /** IEM display name per DAC key; an empty name means the user said theirs is not listed. */
  val deviceIems: StateFlow<Map<String, String>> = _deviceIems.asStateFlow()

  fun setDeviceIem(deviceKey: String, iem: String) {
    val next = _deviceIems.value + (deviceKey to iem)
    settings.putString(DEVICE_IEMS, Json.encodeToString(iemMap, next))
    _deviceIems.value = next
  }

  private val _selectedTarget = MutableStateFlow(settings.getStringOrNull(SELECTED_TARGET))
  val selectedTarget: StateFlow<String?> = _selectedTarget.asStateFlow()

  fun setSelectedTarget(name: String?) = putOrRemove(SELECTED_TARGET, name, _selectedTarget)

  /** The EQ last in use, as JSON. */
  var lastEq: String?
    get() = settings.getStringOrNull(LAST_EQ)
    set(value) = if (value == null) settings.remove(LAST_EQ) else settings.putString(LAST_EQ, value)

  private fun putOrRemove(
    key: String,
    value: String?,
    state: MutableStateFlow<String?>,
  ) {
    if (value == null) settings.remove(key) else settings.putString(key, value)
    state.value = value
  }

  private fun readNormalization(): Normalization {
    val default = Normalization()
    val stored = settings.getStringOrNull(NORMALIZE_MODE)
    return Normalization(
      mode = NormalizeMode.entries.firstOrNull { it.name == stored } ?: default.mode,
      freq = settings.getDouble(NORMALIZE_FREQ, default.freq),
      db = settings.getDouble(NORMALIZE_DB, default.db),
    )
  }

  private companion object {
    val iemMap = MapSerializer(String.serializer(), String.serializer())
    const val EXPERIENCE = "experience_level"
    const val DEVICE_IEMS = "device_iems"
    const val LAST_EQ = "last_eq"
    const val THEME = "theme_mode"
    const val ONBOARDING = "onboarding_complete"
    const val NORMALIZE_MODE = "graph_normalize_mode"
    const val NORMALIZE_FREQ = "graph_normalize_freq"
    const val NORMALIZE_DB = "graph_normalize_db"
    const val SELECTED_IEM = "selected_iem"
    const val SELECTED_TARGET = "selected_target"
  }
}
