package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceExtrasState
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.BAND
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.READ
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.REPORT
import io.github.raghavsatyadev.openeq.device.protocol.WalkplayBands.WRITE
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16le
import io.github.raghavsatyadev.openeq.device.transport.i8
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.roundTo
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay

/**
 * Walkplay chips, used by most small USB-C dongles and DSP cables. The Bluetooth variant runs the
 * same commands through [WalkplayBleLink].
 */
class WalkplayHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) :
  LinkHandler(
    link,
    model,
    setOf(
      Extra.EQ_ENABLED,
      Extra.DAC_FILTER,
      Extra.GAIN_MODE,
      Extra.BALANCE,
      Extra.MIC_GAIN,
      Extra.DENOISE,
      Extra.DAC_MODE,
      Extra.OUTPUT_GAIN,
    ),
  ) {
  private val compensation = Compensation(model)

  /** The DAC restarts after some switches and ignores EQ commands until then. */
  private var dacReady: TimeMark? = null

  /** Finds out how many bands the chip really has when the catalog only knows its family. */
  override suspend fun prepare() {
    if (model.config.autoDetectFilterCount != true) return
    val found = countBands()
    if (found in 1 until bandCount) {
      model = model.copy(constraints = model.constraints.copy(maxFilters = found))
    }
  }

  override suspend fun activeSlot(): ActiveSlot {
    ask(REPLY_MS, VERSION, 0) { it }
    val slot =
      link.request(REPORT, bytes(READ, BAND, 0), REPLY_MS) { reply ->
        reply.data.takeIf { it.u8(1) == BAND && it.size > SLOT_AT }?.u8(SLOT_AT)
      } ?: return ActiveSlot(null)
    val off = slot == 0 && model.slots.none { it.id == 0 }
    return ActiveSlot(slot.takeUnless { off }, enabled = !off)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    settle()
    val bands =
      List(bandCount) { index ->
        val data =
          readBand(index, BAND_MS)
            ?: readBand(index, BAND_MS)
            ?: throw NoReplyException("band ${index + 1} of $bandCount")
        toBand(WalkplayBands.read(data))
      }
    // Many chips do not answer this one, which means no gain is set.
    val preamp = ask(GAIN_REPLY_MS, GLOBAL_GAIN, 0) { it.i8(4).toDouble() } ?: 0.0
    return DeviceEq(bands, preamp)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    settle()
    val sent = plan.bands.map { if (it.enabled) toWire(it) else null }
    sent.forEachIndexed { index, band ->
      link.write(REPORT, WalkplayBands.write(index, band, slot))
      delay(20)
    }
    delay(100)
    if (!model.constraints.deviceHandlesPregain) {
      writeGlobalGain(plan.preamp)
      delay(50)
    }
    send(TEMP_WRITE, 0x04, 0, 0, 0xFF, 0xFF, 0)
    delay(50)
    send(FLASH_EQ, 0x01, 0)
    return PushResult(
      disconnects = model.config.disconnectOnSave == true,
      warnings = overflowWarning(sent.filterNotNull(), WalkplayBands.SAMPLE_RATE),
    )
  }

  override suspend fun selectSlot(slot: Int) = send(FLASH_EQ, 1, slot, 0)

  override suspend fun readExtras(): DeviceExtrasState {
    val has = extrasSupport
    settle()
    return DeviceExtrasState(
      dacFilter =
        if (has.dacFilters.isEmpty()) null
        else
          ask(REPLY_MS, DAC_FILTER) { it.u8(3) - 1 }?.let { code ->
            has.dacFilters.indexOf(DAC_FILTERS.getOrNull(code)).takeIf { it >= 0 }
          },
      gainMode = if (has.gainMode) ask(REPLY_MS, GAIN_MODE, 0) { it.u8(3) == 1 } else null,
      balance = if (has.balance) readBalance() else null,
      micGain = if (has.micGain) readMicGain() else null,
      denoise = if (has.denoise) ask(REPLY_MS, DENOISE, 0) { it.u8(3) == 1 } else null,
      dacMode = if (has.dacModes.isEmpty()) null else ask(REPLY_MS, DAC_WORK_MODE) { it.u8(3) },
    )
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    when (change) {
      is ExtraChange.EqEnabled ->
        if (change.enabled) selectSlot(activeSlot ?: model.writableSlots.firstOrNull() ?: 0)
        else send(FLASH_EQ, 0, 0, 0)
      is ExtraChange.DacFilter -> {
        val name = extrasSupport.dacFilters.getOrNull(change.index)
        send(DAC_FILTER, 1, DAC_FILTERS.indexOf(name).coerceAtLeast(0) + 1)
        dacRestarts()
      }
      is ExtraChange.GainMode -> {
        send(GAIN_MODE, 1, if (change.high) 1 else 0)
        dacRestarts()
      }
      is ExtraChange.DacMode -> {
        send(DAC_WORK_MODE, 1, change.mode)
        dacRestarts()
      }
      is ExtraChange.Balance -> writeBalance(change.value)
      is ExtraChange.MicGain -> {
        val raw = (change.db.coerceIn(-15.0, 15.0) * MIC_SCALE).round()
        send(MIC_GAIN, 2, raw, raw shr 8)
      }
      is ExtraChange.Denoise -> send(DENOISE, 1, if (change.enabled) 1 else 0)
      is ExtraChange.OutputGain ->
        writeGlobalGain(change.db.coerceIn(model.constraints.minGain, 0.0))
    }
  }

  private fun toWire(band: EqBand): EqBand {
    val freq = compensation.freqOut(band.freq)
    return band.copy(freq = freq, q = compensation.qOut(band.q, band.gain, band.type, freq))
  }

  private fun toBand(raw: WalkplayBands.Raw): EqBand {
    if (raw.erased) return EqBand.Reset.copy(enabled = false)
    val gain = roundTo(raw.gain, 2)
    val freq = raw.freq.toDouble()
    return EqBand(
      type = raw.type,
      freq = roundTo(compensation.freqIn(freq), 0),
      gain = gain,
      q = roundTo(compensation.qIn(roundTo(raw.q, 2), gain, raw.type, freq), 2),
    )
  }

  private suspend fun readBand(
    index: Int,
    timeoutMs: Long,
  ): ByteArray? =
    link.request(REPORT, bytes(READ, BAND, 0, 0, index, 0), timeoutMs) { reply ->
      reply.data.takeIf { it.u8(1) == BAND && it.size > 33 && it.u8(4) == index }
    }

  /** Bands past the end stay silent, hold nonsense or mirror the first one. */
  private suspend fun countBands(): Int {
    settle()
    var first: List<Byte>? = null
    for (index in 0 until bandCount) {
      val data = readBand(index, 300) ?: readBand(index, 500) ?: return index
      val freq = data.u16le(27)
      if (freq !in 10..24_000 || data.u16le(29) == 0 || data.u8(33) !in 1..5) return index
      val signature = data.slice(10..28)
      if (index == 0) first = signature else if (signature == first) return index
    }
    return bandCount
  }

  private suspend fun writeGlobalGain(db: Double) = send(GLOBAL_GAIN, 2, 0, db.round())

  private suspend fun readBalance(): Int? {
    val right = readChannel(0) ?: return null
    val left = readChannel(1) ?: return null
    return if (left > 0) -left else right
  }

  private suspend fun readChannel(channel: Int): Int? =
    link.request(REPORT, bytes(READ, DAC_BALANCE, 2, channel, 0), REPLY_MS) { reply ->
      reply.data
        .takeIf { it.u8(0) == READ && it.u8(1) == DAC_BALANCE && it.u8(3) == channel }
        ?.u8(5)
    }

  /** Channel 1 is left; centring first announces itself on channel 0 (0..127 per WalkPlay spec). */
  private suspend fun writeBalance(value: Int) {
    if (value == 0) send(DAC_BALANCE, 4, 0, 1, 0, 0)
    else send(DAC_BALANCE, 4, 1, 0, (-value).coerceIn(0, 127), 0)
    send(DAC_BALANCE, 4, 0, 0, value.coerceIn(0, 127), 0)
  }

  private suspend fun readMicGain(): Double? =
    ask(1_000, MIC_GAIN, 0) {
      val hasLength = it.u8(2) == 2 && it.size >= 5 && model.config.schemeNo != 11
      roundTo(it.i16le(if (hasLength) 3 else 2) / MIC_SCALE, 2)
    }

  private suspend fun <T : Any> ask(
    timeoutMs: Long,
    command: Int,
    vararg rest: Int,
    parse: (ByteArray) -> T?,
  ): T? =
    link.request(REPORT, bytes(READ, command, *rest), timeoutMs) { reply ->
      reply.data.takeIf { it.u8(0) == READ && it.u8(1) == command }?.let(parse)
    }

  private suspend fun send(vararg command: Int) = link.write(REPORT, bytes(WRITE, *command))

  private fun dacRestarts() {
    dacReady = TimeSource.Monotonic.markNow() + DAC_RESTART
  }

  private suspend fun settle() {
    dacReady?.let { delay(-it.elapsedNow()) }
    dacReady = null
  }

  private companion object {
    const val FLASH_EQ = 0x01
    const val MIC_GAIN = 0x02
    const val GLOBAL_GAIN = 0x03
    const val TEMP_WRITE = 0x0A
    const val VERSION = 0x0C
    const val DAC_FILTER = 0x11
    const val DAC_BALANCE = 0x16
    const val GAIN_MODE = 0x19
    const val DENOISE = 0x1B
    const val DAC_WORK_MODE = 0x1D

    const val SLOT_AT = 35
    const val REPLY_MS = 2_000L
    const val BAND_MS = 1_000L
    const val GAIN_REPLY_MS = 100L
    const val MIC_SCALE = 32_767 / 15.0
    val DAC_RESTART = 700.milliseconds
    val DAC_FILTERS = listOf("FAST-LL", "FAST-PC", "SLOW-LL", "SLOW-PC", "NON-OS")
  }
}
