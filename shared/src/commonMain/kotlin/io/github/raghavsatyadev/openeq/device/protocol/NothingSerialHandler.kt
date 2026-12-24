package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.f32le
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.dsp.roundTo

/** Nothing and CMF headphones over a Bluetooth serial port. Only "Custom" holds bands. */
class NothingSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  private var operation = 0

  override suspend fun activeSlot(): ActiveSlot {
    val reply = ask(READ_MODE, MODE_REPLY, bytes())
    return ActiveSlot(reply?.takeIf { it.size > PAYLOAD_AT }?.u8(PAYLOAD_AT))
  }

  override suspend fun pull(slot: Int?): DeviceEq? {
    // The built-in presets do not say what they do.
    if (slot != null && slot !in model.writableSlots) return null
    val reply = ask(READ_EQ, EQ_REPLY, bytes(0)) ?: throw NoReplyException("custom EQ")
    val count = reply.u8(PAYLOAD_AT + 1)
    val bandsEnd = BANDS_AT + count * BAND_SIZE
    if (count == 0 || reply.size < bandsEnd) throw DeviceLinkException("The EQ reply is incomplete")
    val bands = List(count) {
      val at = BANDS_AT + it * BAND_SIZE
      EqBand(
        type = type(reply.u8(at)),
        gain = roundTo(reply.f32le(at + 1).toDouble(), 2),
        freq = roundTo(reply.f32le(at + 5).toDouble(), 2),
        q = roundTo(reply.f32le(at + 9).toDouble(), 2),
      )
    }
    return DeviceEq(bands, roundTo(reply.f32le(PAYLOAD_AT + 2).toDouble(), 2))
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    if (slot !in model.writableSlots) throw UnsupportedByDevice("writing to this preset")
    val payload = packet {
      u8(0, plan.bands.size)
      f32le(plan.preamp.toFloat())
      plan.bands.forEach {
        u8(typeCode(it.type))
        f32le(it.gain.toFloat())
        f32le(it.freq.toFloat())
        f32le(it.q.toFloat())
      }
    }
    ask(WRITE_EQ, null, payload) ?: throw NoReplyException("custom EQ was sent")
    return PushResult()
  }

  /** [reply] null takes any answer: devicePEQ does not know which command confirms a write. */
  private suspend fun ask(
    command: Int,
    reply: Int?,
    payload: ByteArray,
  ): ByteArray? {
    if (payload.size > 0xFF) throw DeviceLinkException("EQ payload exceeds Nothing serial frame limit")
    operation = (operation + 1) and 0xFF
    val head = packet {
      u8(0x55, 0x60, 0x01)
      u16le(command)
      u8(payload.size, 0, operation)
      raw(payload)
    }
    val stream = StreamBuffer()
    val request = packet {
      raw(head)
      u16le(crc16(head))
    }
    return link.request(0, request, REPLY_MS) { chunk ->
      stream.append(chunk.data)
      var frame = nextFrame(stream)
      while (frame != null && reply != null && frame.u16le(3) != reply) frame = nextFrame(stream)
      frame
    }
  }

  private fun nextFrame(stream: StreamBuffer): ByteArray? {
    stream.alignTo(0x55)
    if (stream.size < PAYLOAD_AT) return null
    // Byte 5 is the 1-byte payload length; byte 6 is reserved (matching nothingUsbSerialHandler.js).
    val length = PAYLOAD_AT + stream.peek().u8(5)
    return if (stream.size < length) null else stream.take(length)
  }

  private fun type(code: Int): FilterType =
    when (code) {
      0 -> FilterType.LSQ
      2 -> FilterType.HSQ
      else -> FilterType.PK
    }

  private fun typeCode(type: FilterType): Int =
    when (type) {
      FilterType.LSQ -> 0
      FilterType.HSQ -> 2
      else -> 1
    }

  private companion object {
    const val READ_MODE = 49_183
    const val MODE_REPLY = 16_415
    const val READ_EQ = 49_229
    const val EQ_REPLY = 16_461
    const val WRITE_EQ = 61_520
    const val PAYLOAD_AT = 8
    const val BANDS_AT = PAYLOAD_AT + 6
    const val BAND_SIZE = 13
    const val REPLY_MS = 3_000L

    /** CRC-16/MODBUS. */
    fun crc16(data: ByteArray): Int {
      var crc = 0xFFFF
      for (i in data.indices) {
        crc = crc xor data.u8(i)
        repeat(8) { crc = if (crc and 1 != 0) (crc shr 1) xor 0xA001 else crc shr 1 }
      }
      return crc
    }
  }
}
