package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.openeq.device.DeviceConstraints

/** Desktop has no Android AICore; TasteTunerService seamlessly uses Remote/Ollama or Offline engine. */
actual class OnDeviceTasteEngine actual constructor() {
  actual suspend fun checkStatus(): OnDeviceAiStatus =
    OnDeviceAiStatus.Unavailable("Gemini Nano AICore runs on supported Android phones (use Ollama or BYOK on Desktop)")

  actual suspend fun generate(
    prompt: String,
    iemName: String?,
    constraints: DeviceConstraints?,
    experimentalDevice: Boolean,
    sendsPreamp: Boolean,
  ): TasteGenerationResult? = null

  actual fun close() = Unit
}
