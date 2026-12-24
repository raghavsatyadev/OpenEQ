package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.u8

/** FiiO's bigger DACs (K13, K15, K17, R7 ...) over a USB serial port. */
class FiioSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  override suspend fun activeSlot(): ActiveSlot {
    val preset = FiioUsbCodec.value(ask(FiioUsbCodec.PRESET))
    val off = preset == model.config.disabledPresetId
    return ActiveSlot(preset.takeUnless { off }, enabled = !off)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val count = FiioUsbCodec.value(ask(FiioUsbCodec.COUNT))
    if (count !in 1..MAX_BANDS) throw DeviceLinkException("The device reports $count EQ bands")
    val preamp = FiioUsbCodec.gain(ask(FiioUsbCodec.GAIN))
    val bands = List(count) { FiioUsbCodec.band(ask(FiioUsbCodec.BAND, it)) }
    return DeviceEq(bands.sortedBy { it.freq }, preamp)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    tell(FiioUsbCodec.setGain(plan.preamp))
    plan.bands.forEachIndexed { index, band -> tell(FiioUsbCodec.setBand(index, band)) }
    tell(FiioUsbCodec.set(model.config.saveCommandId ?: FiioUsbCodec.SAVE, slot))
    return PushResult(disconnects = model.config.disconnectOnSave == true)
  }

  override suspend fun selectSlot(slot: Int) {
    tell(FiioUsbCodec.set(FiioUsbCodec.EQ_SWITCH, 1))
    tell(FiioUsbCodec.set(FiioUsbCodec.PRESET, slot))
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    tell(FiioUsbCodec.set(FiioUsbCodec.EQ_SWITCH, if (change.enabled) 1 else 0))
    if (change.enabled && activeSlot != null) {
      tell(FiioUsbCodec.set(FiioUsbCodec.PRESET, activeSlot))
    }
  }

  private suspend fun ask(
    command: Int,
    vararg data: Int,
  ): ByteArray =
    exchange(FiioUsbCodec.get(command, *data), READ_MS)
      ?: throw NoReplyException("command 0x${command.toString(16)}")

  /** Writes are paced by their answer, but not every model sends one. */
  private suspend fun tell(command: ByteArray) {
    exchange(command, WRITE_MS)
  }

  private suspend fun exchange(
    command: ByteArray,
    timeoutMs: Long,
  ): ByteArray? {
    val stream = StreamBuffer()
    return link.request(0, command, timeoutMs) { chunk ->
      stream.append(chunk.data)
      var frame = FiioUsbCodec.nextFrame(stream)
      while (frame != null && frame.u8(4) != command.u8(4)) frame = FiioUsbCodec.nextFrame(stream)
      frame
    }
  }

  private companion object {
    const val READ_MS = 5_000L
    const val WRITE_MS = 1_500L
    const val MAX_BANDS = 31
  }
}
