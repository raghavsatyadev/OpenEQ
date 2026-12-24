package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.transport.i32be
import io.github.raghavsatyadev.openeq.device.transport.i8
import io.github.raghavsatyadev.openeq.device.transport.packet
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.device.transport.u16be
import io.github.raghavsatyadev.openeq.device.transport.u8
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlin.math.log10
import kotlin.math.pow

/** One 16 byte Topping frame: a command and a 32 bit value, maybe part [index] of [total]. */
internal class ToppingFrame(
  val total: Int,
  val index: Int,
  val command: Int,
  val value: Int,
) {
  companion object {
    const val READ = 16
    const val WRITE = 32

    fun build(
      command: Int,
      value: Int,
      kind: Int,
    ): ByteArray = packet {
      u8(0x22, 0x33, kind, 1, 1)
      u16be(command)
      i32be(value)
      u8(0, 0, 0x66, 0x77, 0)
    }

    fun parse(data: ByteArray): ToppingFrame? {
      if (data.size < 15 || data.u8(0) != 0x22 || data.u8(1) != 0x33) return null
      if (data.u8(13) != 0x66 || data.u8(14) != 0x77) return null
      return ToppingFrame(data.u8(3), data.u8(4), data.u16be(5), data.i32be(7))
    }
  }
}

/** Puts the stored profiles together from the frames of one upload. */
internal class ToppingUpload {
  val profiles = mutableListOf<ToppingProfile>()
  private var expected: Int? = null
  private var words = mutableMapOf<Int, Int>()

  var done = false
    private set

  fun add(frame: ToppingFrame) {
    if (done || frame.command != ToppingHidHandler.UPLOAD) return
    val total = frame.total
    if (total == 2) {
      if (frame.index == 0) {
        expected = frame.value
        profiles.clear()
        words = mutableMapOf()
      }
      return
    }
    if (total < MIN_FRAMES) return
    val count = expected
    if (count != null && frame.index == 0) words = mutableMapOf()
    words[frame.index] = frame.value
    if ((0 until total).any { it !in words }) return
    profiles += ToppingProfile(words)
    words = mutableMapOf()
    done = count == null || (count > 0 && profiles.size >= count)
  }

  private companion object {
    const val MIN_FRAMES = 70
  }
}

/** One stored profile as the device's own words. */
internal class ToppingProfile(private val words: Map<Int, Int>) {
  private fun word(i: Int) = words[i] ?: 0

  val name: String
    get() {
      val text = StringBuilder()
      for (i in 0 until 16) {
        val char = word(i / 4) ushr (8 * (i % 4)) and 0xFF
        if (char == 0) break
        if (char in 0x20..0x7E) text.append(char.toChar())
      }
      return text.trim().toString()
    }

  val preamp: Double
    get() {
      val raw = word(5).toUInt().toDouble()
      if (raw <= 0) return 0.0
      return ((20 * log10(raw / UNITY) * 10).round() / 10.0).coerceIn(-12.0, 12.0)
    }

  fun bands(
    count: Int,
    right: Boolean = false,
  ): List<EqBand> = List(count) { band(it, right) }

  private fun band(
    index: Int,
    right: Boolean,
  ): EqBand {
    val at = (if (right) 41 else 8) + index * 3
    val packed = word(at)
    val freq = word(at + 1)
    val q = word(at + 2) / 10_000.0
    return EqBand(
      type =
        when (packed shr 8 and 0xFF) {
          2 -> FilterType.LPF
          3 -> FilterType.HPF
          4 -> FilterType.LSQ
          5 -> FilterType.HSQ
          else -> FilterType.PK
        },
      freq = if (freq > 0) freq.toDouble() else 1000.0,
      gain = byteArrayOf((packed shr 16).toByte()).i8(0) / 10.0,
      q = if (q > 0) q else 0.707,
      enabled = packed and 0xFF == 1 && freq > 0,
    )
  }

  companion object {
    /** Q7.25: the word for 0 dB. */
    private const val UNITY = 33_554_432.0

    fun encodePreamp(db: Double): Int = (UNITY * 10.0.pow(db.coerceIn(-12.0, 12.0) / 20)).round()
  }
}
