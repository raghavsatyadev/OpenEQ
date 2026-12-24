package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.BandRegisters
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i16le
import io.github.raghavsatyadev.openeq.device.transport.i8
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlinx.coroutines.delay

/** KT Micro chips: every value sits in a register, written with 10-byte packets. */
class KtMicroHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model, setOf(Extra.EQ_ENABLED)) {
  /** Older firmware plays twice the frequency it is given. */
  private val freqScale = if (model.config.compensate2X == true) 2 else 1

  override suspend fun activeSlot(): ActiveSlot {
    val slot = exchange(SLOT_REGISTER, READ, 3).u8(6)
    val enabled = slot != model.config.disabledPresetId
    return ActiveSlot(slot.takeIf { enabled }, enabled)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val bands =
      List(bandCount) { index ->
        val registers = registers(index)
        val level = exchange(registers.freq, READ)
        val width = exchange(registers.q, READ)
        val freq = level.u16le(8) * freqScale
        EqBand(
          type =
            when (width.u8(8)) {
              3 -> FilterType.LSQ
              4 -> FilterType.HSQ
              else -> FilterType.PK
            },
          freq = freq.toDouble(),
          gain = level.i16le(6) / 10.0,
          q = width.u16le(6) / 1000.0,
          enabled = freq > 0,
        )
      }
    return DeviceEq(bands, exchange(PREGAIN_REGISTER, READ).i8(6).toDouble())
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    // Select target slot whenever EQ is off or a different slot is active so writes land on [slot].
    val active = activeSlot()
    if (active.enabled == false || active.id != slot) selectSlot(slot)
    // Apply negative preamp BEFORE writing new boosts (using floor so headroom is never rounded up).
    if (!model.constraints.deviceHandlesPregain && plan.preamp < 0.0) {
      write(PREGAIN_REGISTER, WRITE, kotlin.math.floor(plan.preamp).toInt())
    }
    plan.bands.forEachIndexed { index, band ->
      val registers = registers(index)
      val gain = (band.gain * 10).round()
      val freq = (band.freq / freqScale).round()
      val q = (band.q * 1000).round()
      val type =
        when (band.type) {
          FilterType.LSQ -> 3
          FilterType.HSQ -> 4
          else -> 0
        }
      write(registers.freq, WRITE, gain, gain shr 8, freq, freq shr 8)
      write(registers.q, WRITE, q, q shr 8, type)
    }
    if (!model.constraints.deviceHandlesPregain && plan.preamp >= 0.0) {
      write(PREGAIN_REGISTER, WRITE, kotlin.math.floor(plan.preamp).toInt())
    }
    write(0, COMMIT)
    delay(1_000)
    return PushResult(disconnects = model.config.disconnectOnSave == true)
  }

  override suspend fun selectSlot(slot: Int) {
    exchange(SLOT_REGISTER, WRITE, slot)
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    val slot =
      if (change.enabled) activeSlot ?: model.writableSlots.firstOrNull()
      else model.config.disabledPresetId
    selectSlot(slot ?: throw UnsupportedByDevice("switching the EQ off"))
  }

  private fun registers(index: Int): BandRegisters =
    model.config.bandRegisters?.getOrNull(index)
      ?: ((model.config.baseRegister ?: FIRST_REGISTER) + index * 2).let { BandRegisters(it, it + 1) }

  private suspend fun write(
    register: Int,
    command: Int,
    vararg data: Int,
  ) = link.write(REPORT, frame(register, command, data))

  private suspend fun exchange(
    register: Int,
    command: Int,
    vararg data: Int,
  ): ByteArray =
    link.request(REPORT, frame(register, command, data), 1_000) { reply ->
      reply.data.takeIf { it.u8(0) == register && it.u8(4) == command }
    } ?: throw NoReplyException("register 0x${register.toString(16)}")

  private fun frame(
    register: Int,
    command: Int,
    data: IntArray,
  ): ByteArray = bytes(register, 0, 0, 0, command, 0, *data).copyOf(10)

  private companion object {
    const val REPORT = 0x4B
    const val READ = 0x52
    const val WRITE = 0x57
    const val COMMIT = 0x53
    const val SLOT_REGISTER = 0x24
    const val FIRST_REGISTER = 0x26
    const val PREGAIN_REGISTER = 0x66
  }
}
