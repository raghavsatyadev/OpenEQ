package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.roundTo
import kotlinx.coroutines.delay

/** FiiO and Jcally/Snowsky DACs over USB HID. */
class FiioHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  private val report = model.config.reportId ?: DEFAULT_REPORT
  private val compensation = Compensation(model, qTypes = setOf(FilterType.PK))

  /** The preset that means "EQ off"; FiiO numbers it right after the user slots. */
  private val offPreset = model.config.disabledPresetId ?: model.constraints.maxFilters

  override suspend fun activeSlot(): ActiveSlot {
    val preset = ask(FiioUsbCodec.PRESET) { FiioUsbCodec.value(it) }
    return ActiveSlot(preset.takeIf { it != offPreset }, enabled = preset != offPreset)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val count = ask(FiioUsbCodec.COUNT) { FiioUsbCodec.value(it) }
    if (count !in 1..MAX_BANDS) throw DeviceLinkException("The device reports $count EQ bands")
    val preamp = ask(FiioUsbCodec.GAIN) { FiioUsbCodec.gain(it) }
    val bands =
      List(count) { index ->
        val band =
          ask(FiioUsbCodec.BAND, index) { reply ->
            reply.takeIf { FiioUsbCodec.bandIndex(it) == index }?.let(FiioUsbCodec::band)
          }
        band.copy(q = realQ(band))
      }
    return DeviceEq(bands, preamp)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val limits = model.constraints
    link.write(
      report,
      FiioUsbCodec.setGain(plan.preamp.coerceIn(limits.minGain, limits.maxGain)),
    )
    link.write(report, FiioUsbCodec.set(FiioUsbCodec.COUNT, plan.bands.size))
    delay(100)
    plan.bands.forEachIndexed { index, band ->
      link.write(report, FiioUsbCodec.setBand(index, band.copy(q = sentQ(band))))
    }
    delay(100)
    link.write(
      report,
      FiioUsbCodec.set(model.config.saveCommandId ?: FiioUsbCodec.SAVE, slot),
    )
    return PushResult(disconnects = model.config.disconnectOnSave == true)
  }

  override suspend fun selectSlot(slot: Int) =
    link.write(report, FiioUsbCodec.set(FiioUsbCodec.PRESET, slot))

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    selectSlot(
      if (change.enabled) activeSlot ?: model.writableSlots.firstOrNull() ?: 0 else offPreset
    )
  }

  private fun sentQ(band: EqBand): Double =
    if (compensation.fixesShelf(band.type)) compensation.shelfOut(band.q, band.gain)
    else compensation.qOut(band.q, band.gain, band.type, band.freq)

  private fun realQ(band: EqBand): Double =
    roundTo(
      if (compensation.fixesShelf(band.type)) compensation.shelfIn(band.q, band.gain)
      else compensation.qIn(band.q, band.gain, band.type, band.freq),
      2,
    )

  private suspend fun <T : Any> ask(
    command: Int,
    vararg data: Int,
    parse: (ByteArray) -> T?,
  ): T {
    repeat(2) {
      link
        .request(report, FiioUsbCodec.get(command, *data), REPLY_MS) { reply ->
          if (FiioUsbCodec.answers(reply.data, command)) parse(reply.data) else null
        }
        ?.let { return it }
    }
    throw NoReplyException("command 0x${command.toString(16)}")
  }

  private companion object {
    const val DEFAULT_REPORT = 7
    const val REPLY_MS = 2_000L
    const val MAX_BANDS = 31
  }
}
