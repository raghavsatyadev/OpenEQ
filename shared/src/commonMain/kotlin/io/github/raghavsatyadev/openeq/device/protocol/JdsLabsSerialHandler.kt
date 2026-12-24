package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** JDS Labs Element IV: JSON messages over USB serial, each ended by a zero byte. */
class JdsLabsSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override suspend fun activeSlot(): ActiveSlot {
    val input = describe().at("Configuration", "General", "Input Mode").text("Current")
    return ActiveSlot(if (input == "USB") HEADPHONES else RCA)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val filters =
      describe().at("Configuration", "DSP", "Headphone")
        ?: throw DeviceLinkException("The device sent no EQ")
    val bands = NAMES.map { name ->
      val values = filters.at(name)
      EqBand(
        type = typeOf(name),
        freq = values.at("Frequency").number("Current") ?: defaultFreq(name),
        gain = values.at("Gain").number("Current") ?: 0.0,
        q = values.at("Q").number("Current") ?: DEFAULT_Q,
      )
    }
    return DeviceEq(bands, filters.at("Preamp", "Gain").number("Current") ?: 0.0)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val warnings = mutableListOf<String>()
    val room = FilterType.entries.associateWith { type -> NAMES.filter { typeOf(it) == type } }
    val placed = mutableMapOf<String, EqBand>()
    for ((type, bands) in plan.bands.filter { it.isAudible }.groupBy { it.type }) {
      val names = room[type] ?: continue
      names.zip(bands).toMap(placed)
      if (bands.size > names.size) {
        warnings += "The device has ${names.size} ${type.label} filters, so the rest were left out"
      }
    }
    // Older firmware has fewer filters and ignores the names it does not know.
    val known = describe().at("Configuration", "DSP", "Headphone")?.keys.orEmpty()
    if (known.isNotEmpty() && placed.keys.any { it !in known }) {
      warnings += "Update the device firmware: it does not know all of these filters yet"
    }
    val reply = exchange(update(plan.preamp, placed))
    if ((reply["Status"] as? JsonPrimitive)?.booleanOrNull != true) {
      throw DeviceLinkException("The device refused the EQ")
    }
    return PushResult(warnings = warnings)
  }

  private fun update(
    preamp: Double,
    placed: Map<String, EqBand>,
  ): JsonObject = buildJsonObject {
    put("Product", PRODUCT)
    put("FormatOutput", true)
    put("Action", "Update")
    putJsonObject("Configuration") {
      putJsonObject("DSP") {
        putJsonObject("Headphone") {
          putJsonObject("Preamp") {
            put("Gain", preamp)
            put("Mode", "AUTO")
          }
          NAMES.forEach { putFilter(it, placed[it]) }
        }
      }
    }
  }

  private fun JsonObjectBuilder.putFilter(
    name: String,
    band: EqBand?,
  ) {
    putJsonObject(name) {
      put("Gain", band?.gain ?: 0.0)
      put("Frequency", band?.freq ?: defaultFreq(name))
      put("Q", band?.q ?: DEFAULT_Q)
      put("Type", name.substringBefore(' ').uppercase())
    }
  }

  private suspend fun describe(): JsonObject =
    exchange(
      buildJsonObject {
        put("Product", PRODUCT)
        put("Action", "Describe")
      }
    )

  private suspend fun exchange(message: JsonObject): JsonObject {
    val stream = StreamBuffer()
    return link.request(0, message.toString().encodeToByteArray() + 0, REPLY_MS) { chunk ->
      stream.append(chunk.data)
      var reply: JsonObject? = null
      while (reply == null) {
        val end = stream.peek().indexOf(0)
        if (end < 0) break
        reply = parse(stream.take(end).decodeToString())
        stream.skip(1)
      }
      reply
    } ?: throw NoReplyException("EQ settings")
  }

  private fun parse(text: String): JsonObject? =
    try {
      Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
      null
    }

  private fun JsonObject?.at(vararg path: String): JsonObject? =
    path.fold(this) { node, key -> node?.get(key) as? JsonObject }

  private fun JsonObject?.text(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.contentOrNull

  private fun JsonObject?.number(key: String): Double? =
    (this?.get(key) as? JsonPrimitive)?.doubleOrNull

  private companion object {
    const val PRODUCT = "JDS Labs Element IV"
    const val HEADPHONES = 0
    const val RCA = 1
    const val REPLY_MS = 5_000L
    const val DEFAULT_Q = 0.707

    val NAMES =
      List(2) { "Lowshelf ${it + 1}" } +
        List(8) { "Peaking ${it + 1}" } +
        List(2) { "Highshelf ${it + 1}" }

    fun typeOf(name: String): FilterType =
      when {
        name.startsWith("Low") -> FilterType.LSQ
        name.startsWith("High") -> FilterType.HSQ
        else -> FilterType.PK
      }

    fun defaultFreq(name: String): Double =
      when (typeOf(name)) {
        FilterType.LSQ -> 80.0
        FilterType.HSQ -> 10_000.0
        else -> 1_000.0
      }
  }
}
