package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.PacketBuilder
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.i32le
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** Headsets on Airoha chips (Audeze Maxwell). Reading is the same over serial and BLE. */
abstract class AirohaHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : LinkHandler(link, model) {
  override val sendsPreamp: Boolean
    get() = false

  override suspend fun pull(slot: Int?): DeviceEq {
    val stream = StreamBuffer()
    val request = bytes(0x05, 0x5A, 0x06, 0x00, 0x00, 0x0A, slot ?: 0, 0xEF, 0xE8, 0x03)
    val reply =
      link.request(0, request, REPLY_MS) { chunk ->
        stream.append(chunk.data).alignTo(0x05, 0x5B, 0xBD)
        if (stream.size >= REPLY_SIZE) stream.take(REPLY_SIZE) else null
      } ?: throw NoReplyException("EQ preset")
    val bands = List(minOf(BAND_COUNT, reply.u8(5))) {
      val at = 13 + it * 18
      EqBand(
        type = FilterType.PK,
        freq = reply.i32le(at + 2) / 100.0,
        gain = reply.i32le(at + 6) / 100.0,
        q = reply.i32le(at + 14) / 100.0,
      )
    }
    return DeviceEq(bands, preamp = null)
  }

  protected fun PacketBuilder.bandHead(band: EqBand) {
    val type =
      when (band.type) {
        FilterType.LSQ -> 3
        FilterType.HSQ -> 4
        else -> 2
      }
    u8(0x01, type)
    i32le((band.freq * 100).round())
    i32le((band.gain * 100).round())
  }

  protected companion object {
    const val BAND_COUNT = 10
    private const val REPLY_SIZE = 193
    private const val REPLY_MS = 5_000L
  }
}

class AirohaSerialHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : AirohaHandler(link, model) {
  /** The headset wants the same bands once per sample rate it can run at. */
  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    val body = packet {
      u8(0x03, 0x0E, 0x00)
      i32le(slot)
      u8(SAMPLE_RATES.size)
      for (rate in SAMPLE_RATES) {
        u8(0x00, 0x67, 0x00, BAND_COUNT, 0x00)
        i32le(rate)
        plan.bands.take(BAND_COUNT).forEach {
          bandHead(it)
          i32le((it.q * 100).round())
          i32le(200)
        }
      }
    }
    link.write(
      packet {
        u8(0x05, 0x5A, 0x4F)
        u16le(body.size + 2)
        raw(body)
      }
    )
    return PushResult()
  }

  private companion object {
    val SAMPLE_RATES = listOf(44_100, 48_000, 88_200, 96_000, 44_100, 48_000)
  }
}

class AirohaBleHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : AirohaHandler(link, model) {
  /** This packet has no preset number: the headset writes it to the preset that plays. */
  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    link.write(
      packet {
        u8(0x05, 0x5A, 0xBD, 0x00, 0x01, 0x0A, 0x00, 0xEF, 0x01, 0x00, 0x00, 0x00, 0x00)
        plan.bands.take(BAND_COUNT).forEach {
          bandHead(it)
          i32le(0)
          i32le((it.q * 100).round())
        }
      }
    )
    return PushResult()
  }
}
