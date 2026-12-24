package io.github.raghavsatyadev.openeq.dsp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Poweramp Equalizer preset files: a JSON array of parametric presets. */
internal object PowerampJson {
  private const val BASS_TONE = 0
  private const val TREBLE_TONE = 1
  private const val PEAKING = 3
  private const val LOW_SHELF = 4
  private const val HIGH_SHELF = 5

  fun looksLike(text: String): Boolean {
    val start = text.trimStart().firstOrNull()
    return (start == '[' || start == '{') && "\"bands\"" in text
  }

  fun parse(text: String): List<ParsedEq> {
    val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() ?: return emptyList()
    val presets = root as? JsonArray ?: JsonArray(listOf(root))
    return presets.mapNotNull { (it as? JsonObject)?.let(::preset) }
  }

  private fun preset(json: JsonObject): ParsedEq? {
    val rows = json["bands"] as? JsonArray ?: return null
    val warnings = mutableListOf<String>()
    val bands =
      rows.mapIndexedNotNull { index, element ->
        val row = element as? JsonObject ?: return@mapIndexedNotNull null
        val code = row["type"].primitive?.intOrNull ?: PEAKING
        val rawGain = row["gain"].primitive?.doubleOrNull?.takeIf { it.isFinite() } ?: 0.0
        val gain = rawGain.coerceIn(-24.0, 24.0)
        val type =
          when (code) {
            // Poweramp always writes its two tone knobs as bands; flat ones carry nothing.
            BASS_TONE -> if (gain == 0.0) return@mapIndexedNotNull null else FilterType.LSQ
            TREBLE_TONE -> if (gain == 0.0) return@mapIndexedNotNull null else FilterType.HSQ
            PEAKING -> FilterType.PK
            LOW_SHELF -> FilterType.LSQ
            HIGH_SHELF -> FilterType.HSQ
            else -> {
              warnings += "Band ${index + 1}: Poweramp filter type $code is not supported"
              return@mapIndexedNotNull null
            }
          }
        val freq =
          row["frequency"].primitive?.doubleOrNull?.takeIf { it.isFinite() && it in 20.0..20_000.0 }
            ?: return@mapIndexedNotNull null
        val q = row["q"].primitive?.doubleOrNull?.takeIf { it.isFinite() && it > 0.0 }?.coerceIn(0.05, 50.0) ?: 0.707
        EqBand(type, freq, gain, q)
      }
    val name = json["name"].primitive?.contentOrNull.orEmpty()
    val preamp = json["preamp"].primitive?.doubleOrNull?.takeIf { it.isFinite() }?.coerceIn(-24.0, 0.0) ?: 0.0
    if (json["parametric"].primitive?.booleanOrNull == false) {
      warnings += "\"$name\" is a graphic preset; bands were read as peaks"
    }
    return ParsedEq(EqProfile(name, preamp, bands), warnings)
  }

  fun export(profiles: List<EqProfile>): String {
    val json = buildJsonArray {
      profiles.forEach { profile ->
        addJsonObject {
          put("name", profile.name.ifBlank { "OpenEQ" })
          put("preamp", roundTo(profile.preamp, EXPORT_DIGITS))
          put("parametric", true)
          putJsonArray("bands") {
            add(band(BASS_TONE, 90.0, 0.0, 0.0))
            add(band(TREBLE_TONE, 10_000.0, 0.0, 0.0))
            profile.bands
              .filter { it.enabled && it.type.usesGain }
              .forEach {
                val code =
                  when (it.type) {
                    FilterType.LSQ -> LOW_SHELF
                    FilterType.HSQ -> HIGH_SHELF
                    else -> PEAKING
                  }
                add(band(code, it.freq, it.gain, it.q))
              }
          }
        }
      }
    }
    return json.toString()
  }

  private fun band(
    type: Int,
    freq: Double,
    gain: Double,
    q: Double,
  ): JsonObject =
    JsonObject(
      mapOf(
        "type" to JsonPrimitive(type),
        "channels" to JsonPrimitive(0),
        "frequency" to JsonPrimitive(roundTo(freq, EXPORT_DIGITS)),
        "q" to JsonPrimitive(roundTo(q, EXPORT_DIGITS)),
        "gain" to JsonPrimitive(roundTo(gain, EXPORT_DIGITS)),
        "color" to JsonPrimitive(0),
      )
    )

  private val JsonElement?.primitive: JsonPrimitive?
    get() = this as? JsonPrimitive
}
