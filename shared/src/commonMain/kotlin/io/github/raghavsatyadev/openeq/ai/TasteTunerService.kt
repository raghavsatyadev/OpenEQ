package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.openeq.data.AiSettingsEntity
import io.github.raghavsatyadev.openeq.device.DeviceConstraints

/**
 * Coordinates the 3-tier Taste Tuner pipeline:
 * 1. On-device Android AICore (Gemini Nano) — free, offline, private
 * 2. Optional Remote BYOK / Local Ollama — user opt-in in Settings (encrypted key in Room)
 * 3. Offline Acoustic Engine — instant deterministic fallback so the user always gets 3 safe presets
 */
class TasteTunerService(
  private val onDevice: OnDeviceTasteEngine = OnDeviceTasteEngine(),
  private val remote: RemoteTasteEngine = RemoteTasteEngine(),
) {
  suspend fun onDeviceStatus(): OnDeviceAiStatus = onDevice.checkStatus()

  suspend fun verifyRemote(config: AiConfig): String? = remote.verify(config)

  suspend fun generate(
    prompt: String,
    iemName: String?,
    config: AiConfig,
    constraints: DeviceConstraints? = null,
    experimentalDevice: Boolean = false,
    sendsPreamp: Boolean = true,
  ): TasteGenerationResult {
    val cleanPrompt = prompt.trim()
    if (cleanPrompt.isEmpty()) {
      return OfflineTasteEngine.generate("balanced musical polish", constraints, experimentalDevice, sendsPreamp)
    }
    return when (config.backendMode) {
      AiBackendMode.OFFLINE_ONLY ->
        OfflineTasteEngine.generate(cleanPrompt, constraints, experimentalDevice, sendsPreamp)

      AiBackendMode.ON_DEVICE_AICORE -> {
        onDevice.generate(cleanPrompt, iemName, constraints, experimentalDevice, sendsPreamp)
          ?: OfflineTasteEngine.generate(cleanPrompt, constraints, experimentalDevice, sendsPreamp).copy(
            note = "Gemini Nano unavailable here; used Offline Acoustic Engine."
          )
      }

      AiBackendMode.REMOTE_BYOK -> {
        if (config.isRemoteConfigured) {
          remote.generate(cleanPrompt, iemName, config, constraints, experimentalDevice, sendsPreamp)
            ?: OfflineTasteEngine.generate(cleanPrompt, constraints, experimentalDevice, sendsPreamp).copy(
              note = "Remote AI did not reply; used Offline Acoustic Engine."
            )
        } else {
          OfflineTasteEngine.generate(cleanPrompt, constraints, experimentalDevice, sendsPreamp).copy(
            note = "Add an API key in Settings to use ${config.remoteProvider.label}; used Offline Engine."
          )
        }
      }

      AiBackendMode.AUTO -> {
        val remoteReady =
          config.isRemoteConfigured &&
            (config.apiKey.isNotBlank() || !config.remoteProvider.requiresKey)
        onDevice.generate(cleanPrompt, iemName, constraints, experimentalDevice, sendsPreamp)
          ?: (if (remoteReady) {
            remote.generate(cleanPrompt, iemName, config, constraints, experimentalDevice, sendsPreamp)
          } else {
            null
          })
          ?: OfflineTasteEngine.generate(cleanPrompt, constraints, experimentalDevice, sendsPreamp)
      }
    }
  }

  fun close() {
    onDevice.close()
    remote.close()
  }
}

fun AiSettingsEntity?.toAiConfig(): AiConfig {
  if (this == null) return AiConfig()
  return AiConfig(
    backendMode = AiBackendMode.entries.firstOrNull { it.name == backendMode } ?: AiBackendMode.AUTO,
    remoteProvider = RemoteAiProvider.entries.firstOrNull { it.name == remoteProvider } ?: RemoteAiProvider.GEMINI,
    baseUrl = baseUrl,
    modelName = modelName,
    apiKey = apiKey,
  )
}

fun AiConfig.toEntity(): AiSettingsEntity =
  AiSettingsEntity(
    id = 1,
    backendMode = backendMode.name,
    remoteProvider = remoteProvider.name,
    baseUrl = baseUrl.trim(),
    modelName = modelName.trim(),
    apiKey = apiKey.trim(),
  )
