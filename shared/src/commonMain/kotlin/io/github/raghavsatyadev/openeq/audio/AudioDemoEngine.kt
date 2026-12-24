package io.github.raghavsatyadev.openeq.audio

import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlinx.coroutines.flow.StateFlow

/** What the demo player can play. */
sealed interface AudioSource {
  /** Equal energy per octave: the quickest way to hear a tonal change. */
  data object PinkNoise : AudioSource

  data class Tone(val freq: Double) : AudioSource

  /** A sine gliding from [from] to [to] Hz in [seconds], then again from the start. */
  data class Sweep(
    val from: Double = 20.0,
    val to: Double = 20_000.0,
    val seconds: Double = 12.0,
  ) : AudioSource

  /** A song of the user's own, looped. */
  data class Track(val clip: WavClip) : AudioSource
}

data class AudioDemoState(
  /** Null when stopped. */
  val playing: AudioSource? = null,
  val eqEnabled: Boolean = true,
  /** 0 to 1, roughly as loud as it feels. Starts gently (-18 dBFS) to protect sensitive IEMs. */
  val volume: Double = 0.35,
  /** Where a track is. */
  val positionMs: Long = 0,
  /** What a tone or sweep plays right now, for the graph's cursor. */
  val freq: Double? = null,
  /** The EQ pushed the signal over full scale a moment ago: lower the preamp. */
  val clipping: Boolean = false,
  /** Why playback stopped by itself. */
  val error: String? = null,
)

/** Plays test signals and songs through the EQ, on whatever the system's audio output is. */
interface AudioDemoEngine {
  val state: StateFlow<AudioDemoState>

  /** Starts [source], or fades over to it. A [AudioSource.Track] starts at [fromMs]. */
  fun play(
    source: AudioSource,
    fromMs: Long = 0,
  )

  fun stop()

  /** Replaces the EQ while playing, without a click. */
  fun setEq(
    bands: List<EqBand>,
    preamp: Double,
  )

  /** The A/B switch: off plays the source untouched. */
  fun setEqEnabled(enabled: Boolean)

  fun setVolume(volume: Double)

  /** Frees the audio output; the engine cannot be used after this. */
  fun close()
}
