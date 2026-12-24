package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceSlot
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.HttpLink
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlin.io.encoding.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Luxsin X9 on the local network. The device keeps a list of presets with their own names. */
class LuxsinNetworkHandler(
  private val http: HttpLink,
  model: ResolvedModel,
) : LinkHandler(http, model, setOf(Extra.EQ_ENABLED)) {
  override suspend fun slotNames(): List<DeviceSlot> =
    presets(read()).mapIndexed { index, preset ->
      DeviceSlot(index, preset.text("name")?.ifBlank { null } ?: "Preset ${index + 1}")
    } + DeviceSlot(NEW_PRESET, "New preset")

  override suspend fun activeSlot(): ActiveSlot {
    val state = read()
    return ActiveSlot(
      state.number("peqSelect")?.toInt() ?: 0,
      enabled = state.number("peqEnable")?.let { it != 0.0 },
    )
  }

  override suspend fun pull(slot: Int?): DeviceEq? {
    if (slot == NEW_PRESET) return null
    val state = read()
    val index = slot ?: state.number("peqSelect")?.toInt() ?: 0
    val preset = presets(state).getOrNull(index) ?: return null
    val filters = preset["filters"]
    // The list travels as text inside the JSON.
    val list = if (filters is JsonPrimitive) parse(filters.content.ifBlank { "[]" }) else filters
    val bands =
      (list as? JsonArray).orEmpty().filterIsInstance<JsonObject>().map {
        EqBand(
          type = TYPES.getOrNull(it.number("type")?.toInt() ?: -1) ?: FilterType.PK,
          freq = it.number("fc") ?: 1_000.0,
          gain = it.number("gain") ?: 0.0,
          q = it.number("q") ?: 1.0,
        )
      }
    return DeviceEq(bands, preset.number("preamp") ?: 0.0)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val filters = buildJsonArray {
      plan.bands.forEach {
        addJsonObject {
          put("type", TYPES.indexOf(it.type).takeIf { i -> i >= 0 } ?: 4)
          put("fc", it.freq)
          put("gain", it.gain)
          put("q", it.q)
        }
      }
    }
    if (slot == NEW_PRESET) {
      send(
        buildJsonObject {
          putJsonObject("peqChange") {
            put("name", "OpenEQ")
            put("filters", filters)
            put("preamp", plan.preamp)
            put("autoPre", 0)
            put("canDel", 1)
          }
        }
      )
      return PushResult()
    }
    val preset =
      presets(read()).getOrNull(slot) ?: throw DeviceLinkException("The device has no such preset")
    send(
      buildJsonObject {
        putJsonArray("peq") {
          addJsonObject {
            put("index", slot)
            put("name", preset.text("name") ?: "Preset ${slot + 1}")
            put("canDel", preset["canDel"] ?: JsonPrimitive(1))
            put("preamp", plan.preamp)
            put("filters", filters.toString())
          }
        }
      }
    )
    return PushResult()
  }

  override suspend fun selectSlot(slot: Int) = enable(true, slot)

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    enable(change.enabled, activeSlot)
  }

  private suspend fun enable(
    enabled: Boolean,
    slot: Int?,
  ) {
    send(
      buildJsonObject {
        put("peqEnable", if (enabled) 1 else 0)
        if (slot != null && slot != NEW_PRESET) put("peqSelect", slot)
      }
    )
  }

  /** Older firmware reports presets only in syncData. */
  private suspend fun read(): JsonObject {
    val quick =
      try {
        fetch("syncPeq")
      } catch (_: DeviceLinkException) {
        null
      }
    return if (quick?.get("peq") is JsonArray) quick
    else fetch("syncData") + quick.orEmpty()
  }

  private operator fun JsonObject.plus(other: Map<String, JsonElement>): JsonObject =
    JsonObject(toMap() + other)

  private suspend fun fetch(action: String): JsonObject =
    parse(decode(http.get("http", "$PATH?action=$action"))) as? JsonObject
      ?: throw DeviceLinkException("The device sent an unreadable answer")

  private suspend fun send(message: JsonObject) {
    http.postForm("http", PATH, "json", encode(message.toString()))
  }

  private fun presets(state: JsonObject): List<JsonObject> =
    (state["peq"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

  private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull

  private fun JsonObject.number(key: String): Double? =
    (get(key) as? JsonPrimitive)?.doubleOrNull

  private fun parse(text: String): JsonElement? =
    try {
      Json.parseToJsonElement(text)
    } catch (_: SerializationException) {
      null
    }

  /** Base64 with a shuffled alphabet. */
  private fun encode(text: String): String =
    swap(Base64.encode(text.encodeToByteArray()), PLAIN, SHUFFLED)

  private fun decode(text: String): String =
    try {
      Base64.decode(swap(text.trim(), SHUFFLED, PLAIN)).decodeToString()
    } catch (e: IllegalArgumentException) {
      throw DeviceLinkException("The device sent an unreadable answer", e)
    }

  private fun swap(
    text: String,
    from: String,
    to: String,
  ): String =
    text.map { char -> from.indexOf(char).let { if (it < 0) char else to[it] } }.joinToString("")

  private companion object {
    const val NEW_PRESET = -1
    const val PATH = "/dev/info.cgi"
    const val SHUFFLED = "KLMPQRSTUVWXYZABCGHdefIJjkNOlmnopqrstuvwxyzabcghiDEF34501289+67/"
    const val PLAIN = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    /** In the device's numbering. */
    val TYPES =
      listOf(
        FilterType.LPF,
        FilterType.HPF,
        FilterType.BPF,
        FilterType.NO,
        FilterType.PK,
        FilterType.LSQ,
        FilterType.HSQ,
        FilterType.APF,
      )
  }
}
