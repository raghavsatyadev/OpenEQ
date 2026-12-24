package io.github.raghavsatyadev.openeq.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withTimeoutOrNull

/** On-device Gemini Nano via ML Kit AICore Prompt API (free, offline, private on supported Android). */
actual class OnDeviceTasteEngine actual constructor() {
  private val modelLazy = lazy { Generation.getClient() }

  actual suspend fun checkStatus(): OnDeviceAiStatus =
    try {
      val status = withTimeoutOrNull(STATUS_TIMEOUT_MS) { modelLazy.value.checkStatus() }
      when (status) {
        FeatureStatus.AVAILABLE -> OnDeviceAiStatus.Ready
        FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> OnDeviceAiStatus.Downloadable
        null -> OnDeviceAiStatus.Unavailable("AICore timed out")
        else -> OnDeviceAiStatus.Unavailable("Gemini Nano is not available on this device")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      OnDeviceAiStatus.Unavailable(e.message ?: "AICore unavailable")
    }

  actual suspend fun generate(
    prompt: String,
    iemName: String?,
    constraints: DeviceConstraints?,
    experimentalDevice: Boolean,
    sendsPreamp: Boolean,
  ): TasteGenerationResult? {
    val status = checkStatus()
    if (status is OnDeviceAiStatus.Unavailable) return null
    if (status is OnDeviceAiStatus.Downloadable) {
      var ready = false
      try {
        // Bound the wait so a multi-GB first-time download never hangs the Generate button forever.
        withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) {
          modelLazy.value
            .download()
            .takeWhile { s ->
              when (s) {
                is DownloadStatus.DownloadCompleted -> {
                  ready = true
                  false
                }
                is DownloadStatus.DownloadFailed -> false
                else -> true
              }
            }
            .collect {}
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        DiagnosticsManager.log(LogLevel.WARN, TAG, "Gemini Nano download failed", e)
        return null
      }
      if (!ready) return null
    }
    return try {
      val fullPrompt = "${TastePromptCodec.buildSystemPrompt(iemName)}\nUser taste: $prompt"
      val req =
        generateContentRequest(TextPart(fullPrompt)) {
          temperature = 0.2f
          maxOutputTokens = 512
        }
      val text =
        withTimeoutOrNull(GENERATE_TIMEOUT_MS) {
          modelLazy.value.generateContent(req).candidates.firstOrNull()?.text.orEmpty()
        } ?: return null
      val parsed = TastePromptCodec.parseResponse(text) ?: return null
      TasteGenerationResult(
        presets = PerceptualCompiler.compile(parsed, constraints, experimentalDevice, sendsPreamp),
        engineLabel = "Gemini Nano (On-device)",
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      DiagnosticsManager.log(LogLevel.WARN, TAG, "Gemini Nano generation failed", e)
      null
    }
  }

  actual fun close() {
    if (modelLazy.isInitialized()) {
      runCatching { modelLazy.value.close() }
    }
  }

  private companion object {
    const val TAG = "AiCoreTaste"
    const val STATUS_TIMEOUT_MS = 5_000L
    const val DOWNLOAD_TIMEOUT_MS = 30_000L
    const val GENERATE_TIMEOUT_MS = 18_000L
  }
}
