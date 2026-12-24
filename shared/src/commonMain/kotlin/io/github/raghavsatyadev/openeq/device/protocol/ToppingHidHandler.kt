package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceSlot
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.round
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Topping DX1 II, E50 II and relatives: one 32 bit value per command, each write echoed. */
class ToppingHidHandler(
  link: DeviceLink,
  model: ResolvedModel,
) :
  LinkHandler(
    link,
    model,
    setOf(Extra.EQ_ENABLED, Extra.DAC_FILTER, Extra.GAIN_MODE),
  ) {
  private class Store(
    val profiles: List<ToppingProfile>,
    val live: Int?,
  ) {
    val readAt = TimeSource.Monotonic.markNow()
  }

  private val canSwitch = model.config.profileSwitch != false
  private val beatCommand = model.config.heartbeatCommand ?: HEARTBEAT
  private val bands = bandCount.coerceIn(1, 11)
  private var store: Store? = null
  private var upload: ToppingUpload? = null
  private var eqEnabled: Boolean? = null

  override val heartbeatMs = 1_000L

  override suspend fun heartbeat() = tell(beatCommand, 1)

  override suspend fun slotNames(): List<DeviceSlot> {
    val names = readStore().profiles.map { it.name }
    return names.mapIndexed { index, name ->
      val shown =
        when {
          name.isEmpty() -> "Profile ${index + 1}"
          names.count { it == name } > 1 -> "$name ${index + 1}"
          else -> name
        }
      DeviceSlot(index, shown)
    }
  }

  override suspend fun activeSlot(): ActiveSlot {
    val live = readStore().live
    return ActiveSlot(live ?: 0, eqEnabled)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val store = readStore()
    val profile = store.profiles.getOrNull(slot ?: store.live ?: 0) ?: store.profiles.first()
    return DeviceEq(profile.bands(bands), profile.preamp)
  }

  /** The device streams all profiles at once, which takes a few seconds, so keep them a while. */
  private suspend fun readStore(): Store {
    store?.takeIf { it.readAt.elapsedNow() < 6.seconds }?.let { return it }
    return withHeartbeat {
      val stream = ToppingUpload()
      upload = stream
      try {
        link.drain()
        wake()
        link.write(0, ToppingFrame.build(UPLOAD, 0, ToppingFrame.READ))
        val live = readLive()
        if (!stream.done) receive(UPLOAD_MS) { stream.takeIf { it.done } }
        if (stream.profiles.isEmpty()) throw NoReplyException("stored EQ profiles")
        Store(stream.profiles.toList(), live).also { store = it }
      } finally {
        upload = null
      }
    }
  }

  private suspend fun wake() {
    tell(CONNECT, 1)
    delay(100)
    tell(AGREEMENT, 1)
    delay(100)
    val state = ask(EQ_STATE, 0, ToppingFrame.READ, PROBE_MS)
    if (state != null) eqEnabled = decodeEnabled(state)
    delay(100)
  }

  private suspend fun readLive(): Int? =
    ask(LIVE_PROFILE, 0, ToppingFrame.READ, PROBE_MS)?.takeIf { it in 0..2 }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult = withHeartbeat {
    store = null
    wake()
    val live = readLive()
    if (live != null && live != slot) {
      if (!canSwitch) {
        throw DeviceLinkException("This device can only store to the profile it is using")
      }
      set(SWITCH_PROFILE, slot)
      delay(400)
    }
    plan.bands.take(bands).forEachIndexed { index, band ->
      writeBand(index, band)
      delay(30)
    }
    val preamp = ToppingProfile.encodePreamp(plan.preamp)
    set(PREAMP_L, preamp)
    set(PREAMP_L + 1, 1)
    set(PREAMP_R, preamp)
    set(PREAMP_R + 1, 1)
    set(APPLY, 0)
    tell(SAVE, 1)
    delay(100)
    PushResult(disconnects = true)
  }

  private suspend fun writeBand(
    index: Int,
    band: EqBand,
  ) {
    val base = 0x9000 or (index + 1 shl 8)
    val type =
      when (band.type) {
        FilterType.LPF -> 2
        FilterType.HPF -> 3
        FilterType.LSQ -> 4
        FilterType.HSQ -> 5
        else -> 1
      }
    for (channel in listOf(base, base + RIGHT)) {
      set(channel + 1, type)
      set(channel + 2, band.freq.coerceIn(20.0, 20_000.0).round())
      set(channel + 3, (band.gain.coerceIn(-12.0, 12.0) * 10).round())
      set(channel + 4, (band.q * 10_000).round())
      set(channel + 5, if (band.enabled) 1 else 0)
    }
    set(APPLY, 0)
  }

  override suspend fun selectSlot(slot: Int) {
    store = null
    link.drain()
    tell(SWITCH_PROFILE, slot)
    receive(ECHO_MS) { frame -> frame.value.takeIf { frame.command == EQ_STATE } }
      ?.let { eqEnabled = decodeEnabled(it) }
  }

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) =
    when (change) {
      is ExtraChange.EqEnabled ->
        selectSlot(if (!change.enabled) -1 else if (canSwitch) (activeSlot ?: 0) else 0)
      is ExtraChange.DacFilter -> tell(FILTER, change.index.coerceIn(0, 7))
      is ExtraChange.GainMode -> tell(HIGH_GAIN, if (change.high) 1 else 0)
      else -> super.apply(change, activeSlot)
    }

  private suspend fun tell(
    command: Int,
    value: Int,
  ) = link.write(0, ToppingFrame.build(command, value, ToppingFrame.WRITE))

  /** Writes [value] and waits for the echo, trying twice. */
  private suspend fun set(
    command: Int,
    value: Int,
  ) {
    repeat(2) { if (ask(command, value, ToppingFrame.WRITE, ECHO_MS) != null) return }
    throw NoReplyException("command 0x${command.toString(16)}")
  }

  private suspend fun ask(
    command: Int,
    value: Int,
    kind: Int,
    timeoutMs: Long,
  ): Int? {
    if (upload == null) link.drain()
    link.write(0, ToppingFrame.build(command, value, kind))
    return receive(timeoutMs) { frame -> frame.value.takeIf { frame.command == command } }
  }

  private suspend fun <T : Any> receive(
    timeoutMs: Long,
    parse: (ToppingFrame) -> T?,
  ): T? =
    link.receive(timeoutMs) { packet ->
      ToppingFrame.parse(packet.data)?.let { frame ->
        upload?.add(frame)
        parse(frame)
      }
    }

  /** The device ends the session when the beat stops, also while a long transfer runs. */
  private suspend fun <T> withHeartbeat(block: suspend () -> T): T = coroutineScope {
    val beat = launch {
      while (true) {
        delay(heartbeatMs)
        heartbeat()
      }
    }
    try {
      block()
    } finally {
      beat.cancel()
    }
  }

  private fun decodeEnabled(raw: Int): Boolean =
    if (raw and 4 != 0) raw and 2 != 0 else raw and 1 != 0

  internal companion object {
    const val UPLOAD = 0x1106
    private const val CONNECT = 0x1101
    private const val SWITCH_PROFILE = 0x110E
    private const val HEARTBEAT = 0x111A
    private const val SAVE = 0x111B
    private const val AGREEMENT = 0x1120
    private const val EQ_STATE = 0x1204
    private const val LIVE_PROFILE = 0x1206
    private const val FILTER = 0x7300
    private const val HIGH_GAIN = 0x7500
    private const val HEADPHONE_VOLUME = 0x7601
    private const val PREAMP_L = 0x9C01
    private const val PREAMP_R = 0x9C03
    private const val APPLY = 0x9E01
    private const val RIGHT = 5

    private const val PROBE_MS = 300L
    private const val ECHO_MS = 1_500L
    private const val UPLOAD_MS = 9_000L
  }
}
