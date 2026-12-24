package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import kotlinx.serialization.json.Json

/** Platform on-device LLM engine (Android AICore Gemini Nano; unavailable on Desktop). */
expect class OnDeviceTasteEngine() {
  suspend fun checkStatus(): OnDeviceAiStatus

  suspend fun generate(
    prompt: String,
    iemName: String?,
    constraints: DeviceConstraints?,
    experimentalDevice: Boolean,
    sendsPreamp: Boolean,
  ): TasteGenerationResult?

  fun close()
}

internal object TastePromptCodec {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun buildSystemPrompt(iemName: String?): String =
    buildString {
      appendLine("You are an acoustic IEM & headphone EQ engineer.")
      if (!iemName.isNullOrBlank()) appendLine("Current earphone/curve: $iemName.")
      appendLine("Convert the user's sound taste into 3 distinct safe EQ presets: Subtle, Balanced, and Bold.")
      appendLine("Return ONLY valid JSON with no markdown fences, matching this exact schema:")
      appendLine(
        """{"presets":[{"title":"Short Name","tier":"Subtle|Balanced|Bold","summary":"1 short line","deltas":{"subBass":0.0,"midBass":0.0,"warmth":0.0,"vocalPresence":0.0,"clarity":0.0,"sibilance":0.0,"air":0.0}}]}"""
      )
      appendLine("Every delta is in dB from -6.0 to +6.0. Negative sibilance reduces harshness/sharpness.")
    }

  fun parseResponse(text: String): List<RawTastePreset>? {
    val start = text.indexOf('{')
    val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val slice = text.substring(start, end + 1)
    val parsed = runCatching { json.decodeFromString<RawTasteResponse>(slice) }.getOrNull() ?: return null
    return parsed.presets.takeIf { it.isNotEmpty() }
  }
}
