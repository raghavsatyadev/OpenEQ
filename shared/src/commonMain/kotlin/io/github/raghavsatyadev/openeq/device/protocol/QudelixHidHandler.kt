package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16be
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlinx.coroutines.delay

/** Qudelix 5K and T71. */
class QudelixHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  /** Report 8 carries commands; older firmware has 7 instead. */
  private val report: Pair<Int, Int> by lazy {
    val declared = link.outputReports
    if (declared.isEmpty()) return@lazy 8 to 64
    listOf(8, 7).firstNotNullOfOrNull { id -> declared[id]?.takeIf { it > 0 }?.let { id to it } }
      ?: throw DeviceLinkException("This is the audio side of the Qudelix, not its EQ interface")
  }

  /** The working preset; the device does not tell which stored one it came from. */
  override suspend fun activeSlot() = ActiveSlot(0)

  override suspend fun pull(slot: Int?): DeviceEq {
    repeat(2) {
      link.drain()
      send(REQ_INIT)
      send(REQ_CONFIG, 0x3C)
      send(REQ_CONFIG, 0xC0)
      send(REQ_STATUS, 0x04)
      send(REQ_PRESET, 0x03)
      receivePreset()?.let { return parsePreset(it) }
    }
    throw NoReplyException("EQ preset")
  }

  private suspend fun receivePreset(): ByteArray? {
    val preset = ByteArray(PRESET_SIZE)
    val seen = mutableSetOf<Int>()
    return link.receive(PRESET_MS) { reply ->
      val raw = reply.data
      if (raw.size < 3 || raw.u16be(1) != RSP_PRESET) return@receive null
      val data = raw.copyOfRange(3, (raw.u8(0) + 1).coerceIn(3, raw.size))
      if (data.size < 7 || data.u8(0) != USER_EQ) return@receive null
      val seq = data.u8(1)
      val idx = seq shr 4
      val total = seq and 0x0F
      if (total <= 0 || idx !in 1..total) return@receive null
      val at = data.u16be(4)
      val chunk = data.copyOfRange(6, data.size)
      if (at + chunk.size <= preset.size) {
        chunk.copyInto(preset, at)
        seen += idx
      }
      preset.takeIf { seen.size == total && (1..total).all { it in seen } }
    }
  }

  private fun parsePreset(data: ByteArray): DeviceEq {
    val bits = Bits(data).apply { skip(32) }
    val preamp = bits.signed(16) / 10.0
    bits.skip(16)
    val freqs = List(BANDS) { bits.unsigned(16) }
    bits.skip(16 * BANDS)
    val bands =
      freqs.mapIndexed { index, freq ->
        val code = bits.unsigned(4)
        val gain = bits.signed(10) / 10.0
        val q = bits.unsigned(14)
        bits.skip(4)
        EqBand(
          type =
            when (code) {
              LPF -> FilterType.LPF
              HPF -> FilterType.HPF
              LOW_SHELF -> FilterType.LSQ
              HIGH_SHELF -> FilterType.HSQ
              else -> FilterType.PK
            },
          freq = if (freq > 0) freq.toDouble() else DEFAULT_FREQS[index],
          gain = gain,
          q = if (q > 0) ((q / 1024.0 * 100).round() / 100.0).coerceAtLeast(0.1) else 1.0,
          enabled = code != BYPASS,
        )
      }
    return DeviceEq(bands.take(bandCount), preamp)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    send(SET_ENABLE, USER_EQ, 1)
    send(SET_TYPE, USER_EQ, PARAMETRIC)
    val preamp = (plan.preamp * 10).round()
    send(SET_PREAMP, USER_EQ, BOTH_EARS, 0, preamp shr 8, preamp)
    plan.bands.forEachIndexed { index, band ->
      val freq = band.freq.coerceIn(20.0, 20_000.0).round()
      val gain = (band.gain * 10).round()
      val q = (band.q * 1024).round()
      send(
        SET_BAND,
        *intArrayOf(USER_EQ, BOTH_EARS, index, code(band)),
        *intArrayOf(freq shr 8, freq, gain shr 8, gain, q shr 8, q),
      )
    }
    if (slot in model.writableSlots) send(SAVE_PRESET, slot)
    return PushResult()
  }

  private fun code(band: EqBand): Int =
    when {
      !band.enabled -> BYPASS
      band.type == FilterType.LSQ -> LOW_SHELF
      band.type == FilterType.HSQ -> HIGH_SHELF
      band.type == FilterType.LPF -> LPF
      band.type == FilterType.HPF -> HPF
      else -> PEAK
    }

  override suspend fun selectSlot(slot: Int) {
    send(SET_ENABLE, USER_EQ, 1)
    send(LOAD_PRESET, slot)
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    send(SET_ENABLE, USER_EQ, if (change.enabled) 1 else 0)
    if (change.enabled && activeSlot != null) send(LOAD_PRESET, activeSlot)
  }

  private suspend fun send(
    command: Int,
    vararg data: Int,
  ) {
    val (id, size) = report
    link.write(
      id,
      packet {
          u8(data.size + 3, 0x80)
          u16be(command)
          u8(*data)
        }
        .copyOf(size),
    )
    delay(15)
  }

  /** Reads fields packed from the lowest bit up. */
  private class Bits(private val data: ByteArray) {
    private var at = 0

    fun skip(count: Int) {
      at += count
    }

    fun unsigned(count: Int): Int {
      var value = 0
      repeat(count) { value = value or ((data.u8(at + it shr 3) shr (at + it and 7) and 1) shl it) }
      at += count
      return value
    }

    fun signed(count: Int): Int = unsigned(count) shl (32 - count) shr (32 - count)
  }

  private companion object {
    const val REQ_INIT = 0x0100
    const val REQ_STATUS = 0x0110
    const val REQ_CONFIG = 0x0120
    const val REQ_PRESET = 0x0123
    const val RSP_PRESET = 0x0128
    const val SET_ENABLE = 0x0700
    const val SET_TYPE = 0x0701
    const val SET_PREAMP = 0x0703
    const val SAVE_PRESET = 0x0708
    const val LOAD_PRESET = 0x0709
    const val SET_BAND = 0x070F

    const val USER_EQ = 0
    const val BOTH_EARS = 3
    const val PARAMETRIC = 1
    const val BANDS = 10
    const val PRESET_SIZE = 128
    const val PRESET_MS = 2_000L

    const val BYPASS = 0
    const val LPF = 1
    const val HPF = 2
    const val LOW_SHELF = 3
    const val HIGH_SHELF = 4
    const val PEAK = 5

    val DEFAULT_FREQS =
      listOf(32.0, 64.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16_000.0)
  }
}
