package io.github.raghavsatyadev.openeq.audio

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToInt
import kotlinx.coroutines.asCoroutineDispatcher

/** Plays on the system's default output through Java Sound. */
fun desktopAudioDemoEngine(): AudioDemoEngine {
  val thread = audioThread()
  return SinkAudioDemoEngine(thread.asCoroutineDispatcher(), thread::shutdown, ::JavaSoundSink)
}

private class JavaSoundSink(sampleRate: Int) : AudioSink {
  private val line: SourceDataLine
  private var bytes = ByteArray(0)

  init {
    val format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
    try {
      line = AudioSystem.getSourceDataLine(format)
      line.open(format, sampleRate / 10 * format.frameSize)
      line.start()
    } catch (e: LineUnavailableException) {
      throw AudioOutputException("The audio output is in use or missing", e)
    } catch (e: IllegalArgumentException) {
      throw AudioOutputException("The audio output cannot play at $sampleRate Hz", e)
    }
  }

  override val bufferFrames: Int
    get() = line.bufferSize / line.format.frameSize

  override fun write(
    samples: FloatArray,
    frames: Int,
  ) {
    val size = frames * line.format.frameSize
    if (bytes.size < size) bytes = ByteArray(size)
    for (i in 0 until frames * 2) {
      val value = (samples[i] * 32_767f).roundToInt().coerceIn(-32_768, 32_767)
      bytes[2 * i] = value.toByte()
      bytes[2 * i + 1] = (value shr 8).toByte()
    }
    if (line.write(bytes, 0, size) < size) throw AudioOutputException("The audio output went away")
  }

  override fun close() {
    line.stop()
    line.close()
  }
}
