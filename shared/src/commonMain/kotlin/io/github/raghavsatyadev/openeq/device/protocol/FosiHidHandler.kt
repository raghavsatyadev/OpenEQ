package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.f32le
import io.github.raghavsatyadev.openeq.device.transport.i32le
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.roundTo
import kotlinx.coroutines.delay

/** Fosi Audio DACs. Bands travel in feature reports, commits and switches in output reports. */
class FosiHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  override val sendsPreamp: Boolean = false
  private val report = model.config.reportId ?: 1
  private val compensation = Compensation(model, qTypes = setOf(FilterType.PK))

  override suspend fun activeSlot(): ActiveSlot {
    val state = readState() ?: return ActiveSlot(null)
    val slot = state.u8(3).takeIf { id -> model.slots.any { it.id == id } }
    return ActiveSlot(slot, enabled = state.u8(2) == 1)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val preset = slot ?: model.writableSlots.firstOrNull() ?: FIRST_CUSTOM
    val rate = readSampleRate()
    val playing = readState()?.u8(3)
    // The firmware only answers for the preset it is playing.
    if (playing != preset) feature(SET_MODE, preset)
    try {
      return DeviceEq(List(bandCount) { readBand(preset, it, rate) }, preamp = null)
    } finally {
      if (playing != null && playing != preset) feature(SET_MODE, playing)
    }
  }

  private suspend fun readBand(
    preset: Int,
    index: Int,
    rate: Double?,
  ): EqBand {
    repeat(2) {
      link.drain()
      link.writeFeature(report, command(PARAMS, preset, index))
      val reply =
        link.readFeature(report)?.let { parseBand(it, preset, index, rate) }
          ?: link.receive(BAND_MS) { parseBand(it.data, preset, index, rate) }
      delay(20)
      if (reply != null) return reply
    }
    throw NoReplyException("EQ band ${index + 1}")
  }

  private fun parseBand(
    raw: ByteArray,
    preset: Int,
    index: Int,
    rate: Double?,
  ): EqBand? {
    val data = body(raw, PARAMS) ?: return null
    if (data.size < 21 || data.u8(2) != preset || data.u8(3) != index) return null
    val code = data.u8(4)
    val type =
      when (code) {
        LOW_SHELF -> FilterType.LSQ
        HIGH_SHELF -> FilterType.HSQ
        else -> FilterType.PK
      }
    val freq = data.f32le(5).toDouble()
    val q = data.f32le(9).toDouble()
    val gain = data.f32le(17).toDouble()
    if (!freq.isFinite() || !q.isFinite() || !gain.isFinite()) return null
    if (freq <= 0) return EqBand.Reset.copy(enabled = false)
    return EqBand(
      type = type,
      freq = roundTo(compensation.freqIn(freq, gain, type, rate), 0),
      gain = roundTo(gain, 2),
      q = roundTo(compensation.qIn(q, gain, type, freq), 2),
      enabled = code != BYPASS,
    )
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val rate = readSampleRate()
    feature(MODE_COUNT, 0, waitMs = 50)
    feature(SET_MODE, slot, waitMs = 30)
    plan.bands.forEachIndexed { index, band ->
      link.writeFeature(report, bandPacket(slot, index, band, rate))
      delay(20)
      link.write(report, command(PARAMS, slot, index))
      delay(20)
    }
    feature(SAVE, slot, waitMs = 50)
    setEnabled(true, slot)
    return PushResult(disconnects = model.config.disconnectOnSave == true)
  }

  private fun bandPacket(
    slot: Int,
    index: Int,
    band: EqBand,
    rate: Double?,
  ): ByteArray {
    val type =
      when (band.type) {
        FilterType.LSQ -> LOW_SHELF
        FilterType.HSQ -> HIGH_SHELF
        else -> PEAK
      }
    val freq = compensation.freqOut(band.freq, band.gain, band.type, rate)
    return packet {
        u8(HEADER, SET_PARAMS, slot, index, type)
        f32le(freq.toFloat())
        f32le(compensation.qOut(band.q, band.gain, band.type, freq).toFloat())
        f32le(0f) // bandwidth, unused next to Q
        f32le(band.gain.toFloat())
      }
      .copyOf(PACKET_SIZE)
  }

  override suspend fun selectSlot(slot: Int) = setEnabled(true, slot)

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    setEnabled(change.enabled, activeSlot)
  }

  private suspend fun setEnabled(
    enabled: Boolean,
    slot: Int?,
  ) {
    link.write(report, command(SET_ENABLE, if (enabled) 1 else 0))
    link.readFeature(report)
    delay(30)
    if (enabled && slot != null) feature(SET_MODE, slot, waitMs = 30)
  }

  private suspend fun readState(): ByteArray? = ask(GET_ENABLE)?.takeIf { it.size >= 4 }

  /** The rate the DSP runs at, which the shelf correction depends on. */
  private suspend fun readSampleRate(): Double? =
    ask(SAMPLE_FORMAT)
      ?.takeIf { it.size >= 6 }
      ?.i32le(2)
      ?.takeIf { it in 8_000..768_000 }
      ?.toDouble()

  private suspend fun ask(id: Int): ByteArray? {
    link.write(report, command(id))
    return link.readFeature(report)?.let { body(it, id) }
  }

  /** The reply from its header on; some systems leave the report id in front. */
  private fun body(
    raw: ByteArray,
    id: Int,
  ): ByteArray? {
    val data = if (raw.u8(0) == report && raw.u8(1) == HEADER) raw.copyOfRange(1, raw.size) else raw
    return data.takeIf { it.u8(0) == HEADER && it.u8(1) == id }
  }

  private suspend fun feature(
    id: Int,
    value: Int,
    waitMs: Long = 0,
  ) {
    link.writeFeature(report, command(id, value))
    delay(waitMs)
  }

  private fun command(vararg values: Int) = bytes(HEADER, *values).copyOf(PACKET_SIZE)

  private companion object {
    const val HEADER = 0x77
    const val PACKET_SIZE = 63
    const val BAND_MS = 200L
    const val FIRST_CUSTOM = 7

    const val SET_MODE = 0x8A
    const val SET_PARAMS = 0x8D

    /** Reads a band as a feature report, commits it as an output report. */
    const val PARAMS = 0x8E
    const val MODE_COUNT = 0x91
    const val SAVE = 0x92
    const val SET_ENABLE = 0x9D
    const val GET_ENABLE = 0x9E
    const val SAMPLE_FORMAT = 0x9F

    const val BYPASS = 0
    const val PEAK = 2
    const val LOW_SHELF = 9
    const val HIGH_SHELF = 10
  }
}
