package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.PacketBuilder
import io.github.raghavsatyadev.openeq.device.transport.i16le
import io.github.raghavsatyadev.openeq.device.transport.i8
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlinx.coroutines.delay

/** Moondrop's first DSP cables: one slot of peaking bands behind a register window. */
class MoondropOldHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override val sendsPreamp: Boolean = false

  override suspend fun activeSlot() = ActiveSlot(0)

  override suspend fun pull(slot: Int?): DeviceEq {
    val bands =
      List(bandCount) { index ->
        val level = read(register(index))
        delay(PAUSE_MS)
        val width = read(register(index) + 1)
        delay(PAUSE_MS)
        EqBand(
          freq = level.u16le(8).toDouble(),
          gain = level.i8(6) / 10.0,
          q = width.i16le(6) / 1000.0,
          enabled = level.u16le(8) > 0,
        )
      }
    return DeviceEq(bands, preamp = null)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    plan.bands.forEachIndexed { index, band ->
      write(register(index), WRITE) {
        u8((band.gain * 10).round().coerceIn(-128, 127), 0)
        u16le(band.freq.toInt())
      }
      delay(PAUSE_MS)
      write(register(index) + 1, WRITE) { u16le((band.q * 1000).round()) }
      delay(PAUSE_MS)
    }
    write(0, SAVE) {}
    return PushResult()
  }

  private fun register(index: Int) = FIRST_REGISTER + index * 2

  private suspend fun read(register: Int): ByteArray =
    link.request(REPORT, frame(register, READ) {}, 1_000) { reply ->
      // Match devicePEQ JS behavior: accept the register echo when present, or any 10-byte reply frame.
      reply.data.takeIf { it.size >= 10 && (it.u8(0) == register || it.u8(4) == READ || it.u8(0) == 0) }
        ?: reply.data.takeIf { it.size >= 10 }
    } ?: throw NoReplyException("register $register")

  private suspend fun write(
    register: Int,
    command: Int,
    data: PacketBuilder.() -> Unit,
  ) = link.write(REPORT, frame(register, command, data))

  private fun frame(
    register: Int,
    command: Int,
    data: PacketBuilder.() -> Unit,
  ): ByteArray =
    packet {
        u8(register, 0, 0, 0, command, 0)
        data()
      }
      .copyOf(10)

  private companion object {
    const val REPORT = 0x4B
    const val FIRST_REGISTER = 38
    const val READ = 'R'.code
    const val WRITE = 'W'.code
    const val SAVE = 'S'.code
    const val PAUSE_MS = 100L
  }
}
