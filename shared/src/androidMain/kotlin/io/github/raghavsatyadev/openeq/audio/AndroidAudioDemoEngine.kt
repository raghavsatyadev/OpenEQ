package io.github.raghavsatyadev.openeq.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import androidx.core.content.ContextCompat
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Plays through [AudioTrack] on the output Android has chosen. Another app taking over the audio
 * stops it, and so does unplugging: test signals must not jump to the speaker.
 */
fun androidAudioDemoEngine(context: Context): AudioDemoEngine {
  val app = context.applicationContext
  val thread = audioThread { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
  lateinit var engine: SinkAudioDemoEngine
  engine =
    SinkAudioDemoEngine(thread.asCoroutineDispatcher(), thread::shutdown) { rate ->
      AudioTrackSink(app, rate) { reason -> engine.interrupt(reason) }
    }
  return engine
}

private class AudioTrackSink(
  private val context: Context,
  sampleRate: Int,
  private val interrupt: (String?) -> Unit,
) : AudioSink {
  private val manager = context.getSystemService(AudioManager::class.java)
  private val attributes =
    AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_MEDIA)
      .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
      .build()
  private val focus =
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
      .setAudioAttributes(attributes)
      .setOnAudioFocusChangeListener { change ->
        val lost =
          change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        if (lost) interrupt(null)
      }
      .build()
  private val unplugged =
    object : BroadcastReceiver() {
      override fun onReceive(
        context: Context,
        intent: Intent,
      ) = interrupt("Playback stopped because the headphones were unplugged")
    }
  private val track: AudioTrack

  init {
    if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
      throw AudioOutputException("Another app is using the audio")
    }
    track =
      try {
        open(sampleRate)
      } catch (e: Exception) {
        manager.abandonAudioFocusRequest(focus)
        // The builder reports a refused format in three different ways.
        throw AudioOutputException("The audio output cannot play at $sampleRate Hz", e)
      }
    var receiverRegistered = false
    try {
      ContextCompat.registerReceiver(
        context,
        unplugged,
        IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
      receiverRegistered = true
      track.play()
    } catch (e: Exception) {
      if (receiverRegistered) runCatching { context.unregisterReceiver(unplugged) }
      runCatching { track.release() }
      runCatching { manager.abandonAudioFocusRequest(focus) }
      throw AudioOutputException("Could not start audio playback", e)
    }
  }

  private fun open(sampleRate: Int): AudioTrack {
    val channels = AudioFormat.CHANNEL_OUT_STEREO
    val encoding = AudioFormat.ENCODING_PCM_FLOAT
    val least = AudioTrack.getMinBufferSize(sampleRate, channels, encoding)
    check(least > 0) { "getMinBufferSize returned $least" }
    val built =
      AudioTrack.Builder()
        .setAudioAttributes(attributes)
        .setAudioFormat(
          AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(channels)
            .setEncoding(encoding)
            .build()
        )
        .setTransferMode(AudioTrack.MODE_STREAM)
        .setBufferSizeInBytes(maxOf(least, sampleRate / 10 * BYTES_PER_FRAME))
        .build()
    check(built.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack did not initialize" }
    return built
  }

  override val bufferFrames: Int
    get() = track.bufferSizeInFrames

  override fun write(
    samples: FloatArray,
    frames: Int,
  ) {
    val count = frames * 2
    val written = track.write(samples, 0, count, AudioTrack.WRITE_BLOCKING)
    if (written < count) throw AudioOutputException("The audio output went away")
  }

  override fun close() {
    runCatching { context.unregisterReceiver(unplugged) }
    runCatching { track.release() }
    runCatching { manager.abandonAudioFocusRequest(focus) }
  }

  private companion object {
    const val BYTES_PER_FRAME = 8
  }
}
