package io.github.raghavsatyadev.openeq.audio

/** A file that cannot be played; the message is for the user. */
class WavFormatException(message: String) : Exception(message)

/** An uncompressed WAV file. Samples are decoded while playing, so only the file is in memory. */
class WavClip private constructor(
  val name: String,
  val sampleRate: Int,
  val channels: Int,
  private val format: Format,
  private val data: ByteArray,
  private val start: Int,
  val frames: Int,
) {
  private enum class Format(val bytes: Int) {
    U8(1),
    S16(2),
    S24(3),
    S32(4),
    F32(4),
    F64(8),
  }

  val durationMs: Long
    get() = frames * 1000L / sampleRate

  /** Sample of [channel] (0 left, 1 right) at [frame], -1 to 1. Mono plays on both sides. */
  fun sample(
    frame: Int,
    channel: Int,
  ): Double {
    val side = if (channel < channels) channel else 0
    val at = start + (frame * channels + side) * format.bytes
    return when (format) {
      Format.U8 -> (byte(at) - 128) / 128.0
      Format.S16 -> (byte(at) or (data[at + 1].toInt() shl 8)) / 32_768.0
      Format.S24 -> (byte(at) or (byte(at + 1) shl 8) or (data[at + 2].toInt() shl 16)) / 8_388_608.0
      Format.S32 -> int(at) / 2_147_483_648.0
      Format.F32 -> finite(Float.fromBits(int(at)).toDouble())
      Format.F64 ->
        finite(
          Double.fromBits((int(at + 4).toLong() shl 32) or (int(at).toLong() and 0xFFFFFFFFL))
        )
    }
  }

  private fun byte(at: Int) = data[at].toInt() and 0xFF

  private fun int(at: Int) =
    byte(at) or (byte(at + 1) shl 8) or (byte(at + 2) shl 16) or (byte(at + 3) shl 24)

  private fun finite(value: Double) = if (value.isFinite()) value.coerceIn(-4.0, 4.0) else 0.0

  companion object {
    /** About ten minutes of CD audio. The whole file stays in memory while it plays. */
    const val MAX_BYTES = 100_000_000

    private const val PCM = 1
    private const val FLOAT = 3
    private const val EXTENSIBLE = 0xFFFE

    /** Reads PCM (8, 16, 24, 32 bit) and float (32, 64 bit) WAV files. */
    fun parse(
      name: String,
      bytes: ByteArray,
    ): WavClip {
      if (bytes.size > MAX_BYTES) throw WavFormatException("Pick a WAV file under 100 MB")
      if (bytes.size < 12 || tag(bytes, 0) != "RIFF" || tag(bytes, 8) != "WAVE") {
        throw WavFormatException("This is not a WAV file")
      }
      var at = 12
      var layout: Layout? = null
      while (at + 8 <= bytes.size) {
        val id = tag(bytes, at)
        val body = at + 8
        val left = bytes.size - body
        // Recorders that were cut off leave 0 or all ones as the size.
        val declared = number(bytes, at + 4, 4)
        val size = if (declared > left) left else declared.toInt()
        if (id == "fmt ") layout = readLayout(bytes, body, size)
        if (id == "data") {
          val found = layout ?: throw WavFormatException("This WAV file has no format details")
          val length = if (size == 0) left else size
          val frames = length / (found.format.bytes * found.channels)
          if (frames == 0) throw WavFormatException("This WAV file is empty")
          return WavClip(name, found.rate, found.channels, found.format, bytes, body, frames)
        }
        // Chunks start on even offsets.
        at = body + size + (size and 1)
      }
      throw WavFormatException("This WAV file has no audio in it")
    }

    private class Layout(
      val rate: Int,
      val channels: Int,
      val format: Format,
    )

    private fun readLayout(
      bytes: ByteArray,
      at: Int,
      size: Int,
    ): Layout {
      if (size < 16) throw WavFormatException("This WAV file is damaged")
      val tag = number(bytes, at, 2).toInt()
      val kind = if (tag == EXTENSIBLE && size >= 26) number(bytes, at + 24, 2).toInt() else tag
      val channels = number(bytes, at + 2, 2).toInt()
      val rate = number(bytes, at + 4, 4)
      val bits = number(bytes, at + 14, 2).toInt()
      val format =
        when (kind to bits) {
          PCM to 8 -> Format.U8
          PCM to 16 -> Format.S16
          PCM to 24 -> Format.S24
          PCM to 32 -> Format.S32
          FLOAT to 32 -> Format.F32
          FLOAT to 64 -> Format.F64
          else -> throw WavFormatException("This WAV file is compressed. Use a PCM or float one")
        }
      if (channels !in 1..32 || rate !in 8_000..192_000) {
        throw WavFormatException("This WAV file has an unusual sample rate or channel count")
      }
      return Layout(rate.toInt(), channels, format)
    }

    private fun tag(
      bytes: ByteArray,
      at: Int,
    ) = bytes.decodeToString(at, at + 4)

    private fun number(
      bytes: ByteArray,
      at: Int,
      count: Int,
    ): Long = (0 until count).sumOf { (bytes[at + it].toLong() and 0xFF) shl (8 * it) }
  }
}
