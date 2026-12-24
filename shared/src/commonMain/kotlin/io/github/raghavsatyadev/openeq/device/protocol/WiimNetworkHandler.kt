package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.HttpLink
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** WiiM streamers on the local network. The EQ belongs to the Wi-Fi input. */
class WiimNetworkHandler(
  private val http: HttpLink,
  model: ResolvedModel,
) : LinkHandler(http, model, setOf(Extra.EQ_ENABLED)) {
  override val sendsPreamp: Boolean
    get() = false

  override suspend fun pull(slot: Int?): DeviceEq {
    val reply = call("EQGetLV2SourceBandEx") {}
    val values =
      (reply["EQBand"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().associate {
        it.primitive("param_name")?.contentOrNull to it.primitive("value")?.doubleOrNull
      }
    val bands = LETTERS.mapNotNull { letter ->
      val mode = values["${letter}_mode"]?.toInt() ?: return@mapNotNull null
      EqBand(
        type = type(mode),
        freq = values["${letter}_freq"] ?: 1_000.0,
        gain = values["${letter}_gain"] ?: 0.0,
        q = values["${letter}_q"] ?: 1.0,
        enabled = mode != OFF,
      )
    }
    return DeviceEq(bands, preamp = null)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    call("EQSetLV2SourceBand") {
      putJsonArray("EQBand") {
        LETTERS.forEachIndexed { index, letter -> band(letter, plan.bands.getOrNull(index)) }
      }
      put("EQStat", "On")
      put("channelMode", "Stereo")
    }
    call("EQSourceSave") { put("Name", PRESET_NAME) }
    return PushResult()
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    call(if (change.enabled) "EQChangeSourceFX" else "EQSourceOff") {}
  }

  private fun JsonArrayBuilder.band(
    letter: Char,
    band: EqBand?,
  ) {
    val used = band?.takeIf { it.isAudible }
    value("${letter}_mode", used?.let { code(it.type) } ?: OFF)
    value("${letter}_freq", used?.freq ?: 1_000.0)
    value("${letter}_q", used?.q ?: 1.0)
    value("${letter}_gain", used?.gain ?: 0.0)
  }

  private fun JsonArrayBuilder.value(
    name: String,
    value: Number,
  ) {
    addJsonObject {
      put("param_name", name)
      put("value", value)
    }
  }

  private suspend fun call(
    command: String,
    more: JsonObjectBuilder.() -> Unit,
  ): JsonObject {
    val payload = buildJsonObject {
      put("pluginURI", PLUGIN)
      put("source_name", "wifi")
      more()
    }
    val query = "/httpapi.asp?command=$command:${payload.toString().encodeURLParameter()}"
    val reply =
      try {
        Json.parseToJsonElement(http.get("https", query)) as? JsonObject
      } catch (_: SerializationException) {
        null
      }
    if (reply?.primitive("status")?.contentOrNull != "OK") {
      throw DeviceLinkException("The WiiM refused $command")
    }
    return reply
  }

  private fun JsonObject.primitive(key: String): JsonPrimitive? = get(key) as? JsonPrimitive

  private fun type(mode: Int): FilterType =
    when (mode) {
      0 -> FilterType.LSQ
      2 -> FilterType.HSQ
      else -> FilterType.PK
    }

  private fun code(type: FilterType): Int =
    when (type) {
      FilterType.LSQ -> 0
      FilterType.HSQ -> 2
      else -> 1
    }

  private companion object {
    const val PLUGIN = "http://moddevices.com/plugins/caps/EqNp"
    const val PRESET_NAME = "HeadphoneEQ"
    const val OFF = -1
    val LETTERS = 'a'..'j'
  }
}
