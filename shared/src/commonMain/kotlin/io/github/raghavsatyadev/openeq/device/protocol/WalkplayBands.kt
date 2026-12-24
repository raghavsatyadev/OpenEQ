package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.i16le
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16le
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

/** The band packet that Walkplay chips and Moondrop's own firmware share. */
internal object WalkplayBands {
  const val REPORT = 0x4B
  const val READ = 0x80
  const val WRITE = 0x01
  const val BAND = 0x09
  const val SAMPLE_RATE = 96_000.0
  const val PACKET_SIZE = 37

  /** Values as the firmware stores them, before any compensation is undone. */
  class Raw(
    val index: Int,
    val type: FilterType,
    val freq: Int,
    val q: Double,
    val gain: Double,
    val erased: Boolean,
  )

  /** [band] null writes an empty band. */
  fun write(
    index: Int,
    band: EqBand?,
    slot: Int,
  ): ByteArray = packet {
    u8(WRITE, BAND, 0x18, 0, index, 0, 0)
    if (band == null) {
      raw(ByteArray(26))
      u8(code(FilterType.PK))
    } else {
      CoefficientEncoder.encode(band, SAMPLE_RATE).forEach { i32le(it) }
      u16le(band.freq.round())
      u16le((band.q * 256).round())
      u16le((band.gain * 256).round())
      u8(code(band.type))
    }
    u8(0, slot, 0)
  }

  fun read(data: ByteArray): Raw {
    val freq = data.u16le(27)
    val q = data.u16le(29)
    val gain = data.i16le(31)
    return Raw(
      index = data.u8(4),
      type = type(data.u8(33)),
      freq = freq,
      q = q / 256.0,
      gain = gain / 256.0,
      erased = freq == 0 || freq == 0xFFFF || q == 0,
    )
  }

  private fun code(type: FilterType): Int =
    when (type) {
      FilterType.LSQ -> 1
      FilterType.HSQ -> 3
      FilterType.LPF -> 4
      FilterType.HPF -> 5
      else -> 2
    }

  private fun type(code: Int): FilterType =
    when (code) {
      1 -> FilterType.LSQ
      3 -> FilterType.HSQ
      4 -> FilterType.LPF
      5 -> FilterType.HPF
      else -> FilterType.PK
    }
}

/** One warning for all bands whose coefficients do not fit the chip's number format. */
internal fun overflowWarning(
  bands: List<EqBand>,
  sampleRate: Double,
): List<String> {
  val hit = bands.filter { it.isAudible && CoefficientEncoder.overflows(it, sampleRate) }
  return if (hit.isEmpty()) emptyList()
  else listOf("Strong ${hit.first().type.label} boosts can exceed what this chip stores")
}
