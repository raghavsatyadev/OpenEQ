package io.github.raghavsatyadev.openeq.audio

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The output cannot be opened or went away; the message is for the user. */
class AudioOutputException(
  message: String,
  cause: Throwable? = null,
) : Exception(message, cause)

/** An open stereo output. Used from one thread only. */
interface AudioSink {
  /** Frames it holds back before they are heard. */
  val bufferFrames: Int

  /** Blocks until [frames] interleaved stereo frames are taken. */
  fun write(
    samples: FloatArray,
    frames: Int,
  )

  fun close()
}

/** The player shared by all platforms; [openSink] opens the platform's output at a sample rate. */
class SinkAudioDemoEngine(
  /** A single thread that may block. */
  dispatcher: CoroutineDispatcher,
  private val onClose: () -> Unit = {},
  private val openSink: (sampleRate: Int) -> AudioSink,
) : AudioDemoEngine {
  private class Request(
    val source: AudioSource,
    val fromMs: Long,
  )

  private val scope = CoroutineScope(SupervisorJob() + dispatcher)
  private val wanted = MutableStateFlow<Request?>(null)
  private val _state = MutableStateFlow(AudioDemoState())
  override val state: StateFlow<AudioDemoState> = _state.asStateFlow()

  @Volatile private var setup = EqSetup()

  init {
    scope.launch {
      while (true) {
        val request = wanted.filterNotNull().first()
        try {
          perform(request)
        } catch (e: AudioOutputException) {
          DiagnosticsManager.recordNonFatal("AudioDemo", "Playback stopped", e)
          fail(request, e.message.orEmpty())
        }
      }
    }
  }

  override fun play(
    source: AudioSource,
    fromMs: Long,
  ) {
    wanted.value = Request(source, fromMs)
    _state.update { it.copy(playing = source, positionMs = fromMs, error = null) }
  }

  override fun stop() {
    wanted.value = null
    _state.update { it.copy(playing = null, freq = null, clipping = false) }
  }

  /** Stops because of something outside the app, which [reason] tells the user. */
  fun interrupt(reason: String?) {
    stop()
    _state.update { it.copy(error = reason) }
  }

  override fun setEq(
    bands: List<EqBand>,
    preamp: Double,
  ) {
    setup = EqSetup(bands, preamp)
  }

  override fun setEqEnabled(enabled: Boolean) = _state.update { it.copy(eqEnabled = enabled) }

  override fun setVolume(volume: Double) =
    _state.update { it.copy(volume = volume.coerceIn(0.0, 1.0)) }

  override fun close() {
    stop()
    scope.cancel()
    onClose()
  }

  /** Plays until another request comes, fades out and returns. */
  private suspend fun perform(first: Request) {
    val source = first.source
    val rate = if (source is AudioSource.Track) source.clip.sampleRate else GENERATED_RATE
    val sink = openSink(rate)
    try {
      var request: Request? = first
      val signal = signalOf(source, rate, first.fromMs)
      val renderer = DemoRenderer(rate, signal, setup, _state.value.eqEnabled)
      var blocks = 0
      while (request != null || !renderer.silent) {
        currentCoroutineContext().ensureActive()
        val latest = wanted.value
        if (latest !== request && request != null) {
          request = latest?.takeIf { signal.retune(it.source) }
        }
        val now = _state.value
        val output = renderer.render(setup, now.eqEnabled, now.volume, audible = request != null)
        if (request != null && blocks++ % BLOCKS_PER_REPORT == 0) report(request, signal, rate, renderer)
        sink.write(output, renderer.frames)
      }
      // Closing cuts off what the output still holds, so let that be silence.
      val silence = FloatArray(renderer.frames * 2)
      repeat(sink.bufferFrames / renderer.frames + 1) { sink.write(silence, renderer.frames) }
    } finally {
      sink.close()
    }
  }

  private fun report(
    request: Request,
    signal: Signal,
    rate: Int,
    renderer: DemoRenderer,
  ) {
    val clipped = renderer.takeClipped()
    _state.update {
      // A newer request may have changed the state already.
      if (wanted.value !== request) it
      else it.copy(positionMs = signal.position * 1000L / rate, freq = signal.freq, clipping = clipped)
    }
  }

  private fun fail(
    request: Request,
    message: String,
  ) {
    if (wanted.compareAndSet(request, null)) interrupt(message)
  }

  private companion object {
    const val GENERATED_RATE = 48_000
    const val BLOCKS_PER_REPORT = 6
  }
}

/** Turns a signal into output blocks: EQ, then volume, then the start and stop fade. */
internal class DemoRenderer(
  sampleRate: Int,
  private val signal: Signal,
  setup: EqSetup,
  eqEnabled: Boolean,
) {
  /** About 10 ms. */
  val frames = sampleRate / 100
  private val left = DoubleArray(frames)
  private val right = DoubleArray(frames)
  private val output = FloatArray(frames * 2)
  private val bank = PeqBank(sampleRate.toDouble(), setup, eqEnabled)
  private val step = 1.0 / (sampleRate * FADE_SECONDS)
  private var gate = 0.0
  private var level = -1.0
  private var clipped = false

  /** True when the fade-out is done. */
  val silent: Boolean
    get() = gate == 0.0

  fun takeClipped(): Boolean = clipped.also { clipped = false }

  fun render(
    setup: EqSetup,
    eqEnabled: Boolean,
    volume: Double,
    audible: Boolean,
  ): FloatArray {
    signal.fill(left, right)
    bank.process(left, right, setup, eqEnabled)
    val wantedLevel = volumeGain(volume)
    if (level < 0) level = wantedLevel
    val wantedGate = if (audible) 1.0 else 0.0
    for (i in 0 until frames) {
      gate = approach(gate, wantedGate, step)
      level = approach(level, wantedLevel, step)
      output[2 * i] = (limit(left[i]) * gate * level).toFloat()
      output[2 * i + 1] = (limit(right[i]) * gate * level).toFloat()
    }
    return output
  }

  /** Soft limiter above 0.85 full scale plus non-finite guard so loud boosts never blast ears/tweeters. */
  private fun limit(value: Double): Double {
    if (!value.isFinite()) {
      clipped = true
      return 0.0
    }
    if (value in -0.85..0.85) return value
    if (value !in -1.0..1.0) clipped = true
    val sign = if (value >= 0.0) 1.0 else -1.0
    val excess = (kotlin.math.abs(value) - 0.85) / 0.15
    return sign * (0.85 + 0.15 * kotlin.math.tanh(excess))
  }

  private companion object {
    const val FADE_SECONDS = 0.03
  }
}
