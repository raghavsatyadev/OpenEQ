package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.openeq.device.DeviceConstraints
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.SafetyAssessment
import io.github.raghavsatyadev.openeq.dsp.SafetyGuard
import io.github.raghavsatyadev.openeq.dsp.roundTo
import kotlin.math.abs
import kotlinx.serialization.Serializable

/** Which AI backend drives the Taste Tuner. */
enum class AiBackendMode(val label: String, val shortLabel: String, val subtitle: String) {
  AUTO("Auto (On-device first)", "Auto", "Uses Gemini Nano when available, then Remote BYOK if set, then offline engine"),
  ON_DEVICE_AICORE("On-device Gemini Nano", "Gemini Nano", "Android AICore offline LLM, falls back to offline acoustic parser"),
  REMOTE_BYOK("Remote / Local API (BYOK)", "API / Ollama", "Uses your own API key or local Ollama server"),
  OFFLINE_ONLY("Offline Acoustic Engine", "Offline", "Instant deterministic perceptual tuner, zero AI calls"),
}

enum class RemoteAiProvider(
  val label: String,
  val shortLabel: String,
  val defaultBaseUrl: String,
  val defaultModel: String,
  val requiresKey: Boolean = true,
) {
  GEMINI("Google Gemini API", "Gemini", "https://generativelanguage.googleapis.com", "gemini-2.5-flash", true),
  OPENAI("OpenAI / Compatible", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", true),
  ANTHROPIC("Anthropic Claude", "Claude", "https://api.anthropic.com", "claude-haiku-4-5-20251001", true),
  OLLAMA("Local Ollama", "Ollama", "http://127.0.0.1:11434", "gemma3:4b", false),
}

data class AiConfig(
  val backendMode: AiBackendMode = AiBackendMode.AUTO,
  val remoteProvider: RemoteAiProvider = RemoteAiProvider.GEMINI,
  val baseUrl: String = "",
  val modelName: String = "",
  val apiKey: String = "",
) {
  val effectiveBaseUrl: String
    get() = baseUrl.trim().ifBlank { remoteProvider.defaultBaseUrl }.trimEnd('/')

  val effectiveModel: String
    get() = modelName.trim().ifBlank { remoteProvider.defaultModel }

  val isRemoteConfigured: Boolean
    get() = !remoteProvider.requiresKey || apiKey.isNotBlank()

  val needsRemoteVerification: Boolean
    get() =
      (backendMode == AiBackendMode.REMOTE_BYOK || backendMode == AiBackendMode.AUTO) &&
        (remoteProvider == RemoteAiProvider.OLLAMA || apiKey.isNotBlank() || backendMode == AiBackendMode.REMOTE_BYOK)

  override fun toString(): String =
    "AiConfig(backendMode=$backendMode, remoteProvider=$remoteProvider, baseUrl=$baseUrl, modelName=$modelName, apiKey=${if (apiKey.isBlank()) "<empty>" else "<redacted>"})"
}

/**
 * 7 perceptual acoustic bands in dB (clamped to -6..+6 dB before DSP compilation).
 * Keeps small on-device LLMs accurate while letting deterministic Kotlin DSP guarantee safe biquads.
 */
@Serializable
data class PerceptualDeltas(
  /** 45 Hz low-shelf rumble/sub-bass. */
  val subBass: Double = 0.0,
  /** 135 Hz punch / mid-bass impact. */
  val midBass: Double = 0.0,
  /** 320 Hz body / warmth (negative removes mud). */
  val warmth: Double = 0.0,
  /** 2400 Hz vocal forwardness / upper mids (negative reduces shout). */
  val vocalPresence: Double = 0.0,
  /** 4800 Hz detail / crispness / transients. */
  val clarity: Double = 0.0,
  /** 7400 Hz sibilance / 'sss' sharpness (negative tames harshness). */
  val sibilance: Double = 0.0,
  /** 12500 Hz high-shelf sparkle / air. */
  val air: Double = 0.0,
) {
  fun scaled(factor: Double): PerceptualDeltas =
    PerceptualDeltas(
      subBass = clamp(subBass * factor),
      midBass = clamp(midBass * factor),
      warmth = clamp(warmth * factor),
      vocalPresence = clamp(vocalPresence * factor),
      clarity = clamp(clarity * factor),
      sibilance = clamp(sibilance * factor),
      air = clamp(air * factor),
    )

  fun clamped(): PerceptualDeltas = scaled(1.0)

  val isFlat: Boolean
    get() =
      abs(subBass) < 0.1 &&
        abs(midBass) < 0.1 &&
        abs(warmth) < 0.1 &&
        abs(vocalPresence) < 0.1 &&
        abs(clarity) < 0.1 &&
        abs(sibilance) < 0.1 &&
        abs(air) < 0.1

  private fun clamp(v: Double): Double =
    if (v.isFinite()) roundTo(v.coerceIn(-MAX_PERCEPTUAL_DB, MAX_PERCEPTUAL_DB), 1) else 0.0

  companion object {
    const val MAX_PERCEPTUAL_DB = 6.0
  }
}

@Serializable
internal data class RawTastePreset(
  val title: String,
  val tier: String = "",
  val summary: String = "",
  val deltas: PerceptualDeltas,
)

@Serializable
internal data class RawTasteResponse(
  val presets: List<RawTastePreset> = emptyList(),
)

/** One hardware-safe, immediately auditionable preset produced by the Taste Tuner. */
data class TastePreset(
  val id: String,
  val title: String,
  val tierLabel: String,
  val summary: String,
  val deltas: PerceptualDeltas,
  val bands: List<EqBand>,
  val preamp: Double,
  val safety: SafetyAssessment,
)

data class TasteGenerationResult(
  val presets: List<TastePreset>,
  val engineLabel: String,
  val note: String? = null,
)

sealed interface OnDeviceAiStatus {
  data object Ready : OnDeviceAiStatus

  data object Downloadable : OnDeviceAiStatus

  data class Unavailable(val reason: String) : OnDeviceAiStatus
}

/**
 * Compiles perceptual deltas into clean, hardware-constrained, stability-checked PEQ bands with
 * automatic anti-clipping preamp.
 */
object PerceptualCompiler {
  private data class BandTemplate(
    val preferredType: FilterType,
    val freq: Double,
    val q: Double,
    val extract: (PerceptualDeltas) -> Double,
  )

  private val templates =
    listOf(
      BandTemplate(FilterType.LSQ, 55.0, 0.71) { it.subBass },
      BandTemplate(FilterType.PK, 140.0, 1.0) { it.midBass },
      BandTemplate(FilterType.PK, 320.0, 1.1) { it.warmth },
      BandTemplate(FilterType.PK, 2400.0, 1.4) { it.vocalPresence },
      BandTemplate(FilterType.PK, 4800.0, 1.6) { it.clarity },
      BandTemplate(FilterType.PK, 7400.0, 2.8) { it.sibilance },
      BandTemplate(FilterType.HSQ, 12_000.0, 0.71) { it.air },
    )

  internal fun compile(
    raw: List<RawTastePreset>,
    constraints: DeviceConstraints? = null,
    experimentalDevice: Boolean = false,
    sendsPreamp: Boolean = true,
  ): List<TastePreset> {
    val allowedTypes = constraints?.types ?: setOf(FilterType.PK, FilterType.LSQ, FilterType.HSQ)
    val maxBands = (constraints?.maxFilters ?: 10).coerceAtLeast(1)
    return raw.take(3).mapIndexed { index, item ->
      val deltas = item.deltas.clamped()
      val rawBands =
        templates
          .mapNotNull { tpl ->
            val g = tpl.extract(deltas)
            if (abs(g) < 0.2) null
            else {
              val type = if (tpl.preferredType in allowedTypes) tpl.preferredType else FilterType.PK
              val q = if (type != tpl.preferredType) 0.75 else tpl.q
              EqBand(type = type, freq = tpl.freq, gain = roundTo(g, 1), q = q, enabled = true)
            }
          }
          .sortedByDescending { abs(it.gain) }
          .take(maxBands)
          .sortedBy { it.freq }
      val safeBands = SafetyGuard.clampSafe(rawBands, constraints)
      val preamp = BiquadMath.autoPreamp(safeBands)
      val safety =
        SafetyGuard.evaluate(
          bands = safeBands,
          preampDb = preamp,
          autoPreampEnabled = true,
          constraints = constraints,
          experimentalDevice = experimentalDevice,
          sendsPreamp = sendsPreamp,
        )
      TastePreset(
        id = "taste_${index}_${item.title.lowercase().filter(Char::isLetterOrDigit).take(12)}",
        title = item.title.ifBlank { defaultTier(index) },
        tierLabel = item.tier.ifBlank { defaultTier(index) },
        summary = item.summary.ifBlank { summarize(deltas) },
        deltas = deltas,
        bands = safeBands,
        preamp = preamp,
        safety = safety,
      )
    }
  }

  private fun defaultTier(index: Int): String =
    when (index) {
      0 -> "Subtle"
      1 -> "Balanced"
      else -> "Bold"
    }

  internal fun summarize(d: PerceptualDeltas): String {
    val parts = mutableListOf<String>()
    if (abs(d.subBass) >= 0.5) parts += "${signed(d.subBass)} sub-bass"
    if (abs(d.midBass) >= 0.5) parts += "${signed(d.midBass)} punch"
    if (abs(d.warmth) >= 0.5) parts += "${signed(d.warmth)} warmth"
    if (abs(d.vocalPresence) >= 0.5) parts += "${signed(d.vocalPresence)} vocals"
    if (abs(d.clarity) >= 0.5) parts += "${signed(d.clarity)} detail"
    if (abs(d.sibilance) >= 0.5) parts += "${signed(d.sibilance)} sibilance"
    if (abs(d.air) >= 0.5) parts += "${signed(d.air)} air"
    return if (parts.isEmpty()) "Gentle tonal polish" else parts.take(4).joinToString(" · ")
  }

  private fun signed(v: Double): String = if (v > 0) "+${roundTo(v, 1)} dB" else "${roundTo(v, 1)} dB"
}
