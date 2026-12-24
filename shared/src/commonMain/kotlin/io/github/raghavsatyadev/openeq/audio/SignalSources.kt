package io.github.raghavsatyadev.openeq.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Produces the samples of one [AudioSource]. */
internal interface Signal {
  /** What is playing now, when that is one pitch. */
  val freq: Double?
    get() = null

  /** Frames into a track. */
  val position: Int
    get() = 0

  fun fill(
    left: DoubleArray,
    right: DoubleArray,
  )

  /** Takes over [source] without a restart; false when a new signal is needed. */
  fun retune(source: AudioSource): Boolean = false
}

internal fun signalOf(
  source: AudioSource,
  sampleRate: Int,
  fromMs: Long,
): Signal =
  when (source) {
    AudioSource.PinkNoise -> PinkNoiseSignal()
    is AudioSource.Tone -> ToneSignal(source.freq, sampleRate)
    is AudioSource.Sweep -> SweepSignal(source, sampleRate)
    is AudioSource.Track -> TrackSignal(source.clip, fromMs)
  }

/** Paul Kellet's filter: white noise shaped to -3 dB per octave within 0.05 dB above 9 Hz. */
private class PinkNoiseSignal : Signal {
  private val random = Random.Default
  private val b = DoubleArray(7)

  override fun fill(
    left: DoubleArray,
    right: DoubleArray,
  ) {
    for (i in left.indices) {
      val white = random.nextDouble() * 2.0 - 1.0
      b[0] = 0.99886 * b[0] + white * 0.0555179
      b[1] = 0.99332 * b[1] + white * 0.0750759
      b[2] = 0.96900 * b[2] + white * 0.1538520
      b[3] = 0.86650 * b[3] + white * 0.3104856
      b[4] = 0.55000 * b[4] + white * 0.5329522
      b[5] = -0.7616 * b[5] - white * 0.0168980
      val pink = b[0] + b[1] + b[2] + b[3] + b[4] + b[5] + b[6] + white * 0.5362
      b[6] = white * 0.115926
      left[i] = pink * LEVEL
      right[i] = left[i]
    }
  }

  private companion object {
    /** Puts peaks near half of full scale, leaving room for boosts. */
    const val LEVEL = 0.055
  }
}

private class ToneSignal(
  freq: Double,
  sampleRate: Int,
) : Signal {
  private val oscillator = Oscillator(sampleRate)
  private var target = oscillator.limit(freq)
  private var now = target

  override val freq: Double
    get() = target

  override fun retune(source: AudioSource): Boolean {
    if (source !is AudioSource.Tone) return false
    target = oscillator.limit(source.freq)
    return true
  }

  override fun fill(
    left: DoubleArray,
    right: DoubleArray,
  ) {
    for (i in left.indices) {
      // Glides, so dragging the frequency does not crackle.
      now += (target - now) * GLIDE
      left[i] = oscillator.next(now)
      right[i] = left[i]
    }
  }

  private companion object {
    const val GLIDE = 0.002
  }
}

private class SweepSignal(
  sweep: AudioSource.Sweep,
  sampleRate: Int,
) : Signal {
  private val oscillator = Oscillator(sampleRate)
  private val from = oscillator.limit(sweep.from)
  private val total = (sweep.seconds.coerceIn(1.0, 120.0) * sampleRate).toInt()
  private val rate = ln(oscillator.limit(sweep.to) / from) / total
  private val edge = sampleRate / 50
  private var at = 0

  override val freq: Double
    get() = from * exp(rate * at)

  override fun fill(
    left: DoubleArray,
    right: DoubleArray,
  ) {
    for (i in left.indices) {
      left[i] = oscillator.next(freq) * edgeFade(at, total, edge)
      right[i] = left[i]
      if (++at >= total) at = 0
    }
  }
}

private class TrackSignal(
  private val clip: WavClip,
  fromMs: Long,
) : Signal {
  private val edge = minOf(clip.sampleRate / 100, clip.frames / 4)

  override var position =
    (fromMs * clip.sampleRate / 1000).coerceIn(0L, clip.frames - 1L).toInt()
    private set

  override fun fill(
    left: DoubleArray,
    right: DoubleArray,
  ) {
    for (i in left.indices) {
      val fade = edgeFade(position, clip.frames, edge)
      left[i] = clip.sample(position, 0) * fade
      right[i] = clip.sample(position, 1) * fade
      if (++position >= clip.frames) position = 0
    }
  }
}

/** A sine whose pitch can change at every sample. */
private class Oscillator(private val sampleRate: Int) {
  private var phase = 0.0

  fun next(freq: Double): Double {
    phase += freq / sampleRate
    if (phase >= 1.0) phase -= 1.0
    return sin(2.0 * PI * phase) * LEVEL
  }

  fun limit(freq: Double) = freq.coerceIn(10.0, sampleRate * 0.45)

  private companion object {
    /** -12 dB: a test tone sounds much louder than music at the same peak. */
    const val LEVEL = 0.25
  }
}

/** Fades both ends over [edge] frames, so a loop has no click where it starts again. */
private fun edgeFade(
  at: Int,
  total: Int,
  edge: Int,
): Double = if (edge <= 0) 1.0 else minOf(1.0, minOf(at, total - 1 - at) / edge.toDouble())

/** Slider position to gain: steps on the slider should sound even. */
internal fun volumeGain(volume: Double): Double = volume.coerceIn(0.0, 1.0).pow(2.5)
