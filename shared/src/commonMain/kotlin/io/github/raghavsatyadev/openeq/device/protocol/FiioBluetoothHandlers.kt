package io.github.raghavsatyadev.openeq.device.protocol

import io.github.raghavsatyadev.openeq.device.DeviceExtrasState
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.protocol.FiioBluetoothCodec.Command
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.NoReplyException
import io.github.raghavsatyadev.openeq.device.transport.StreamBuffer
import io.github.raghavsatyadev.openeq.device.transport.bytes
import io.github.raghavsatyadev.openeq.device.transport.u8
import kotlinx.coroutines.delay

/** What FiiO earphones and receivers share over both kinds of Bluetooth. */
abstract class FiioBluetoothHandler(
  link: DeviceLink,
  model: ResolvedModel,
  implemented: Set<Extra>,
) : LinkHandler(link, model, implemented) {
  override val sendsPreamp: Boolean
    get() = false

  override suspend fun prepare() {
    // The official app greets the device this way; the answer does not matter.
    ask(FiioBluetoothCodec.VERSION, bytes(1), GREETING_MS)
  }

  override suspend fun pull(slot: Int?): DeviceEq {
    val request = FiioBluetoothCodec.readBands()
    val bands =
      exchange(request, FiioBluetoothCodec.GET_BANDS, BANDS_MS)?.let(FiioBluetoothCodec::bands)
        ?: throw NoReplyException("EQ bands")
    return DeviceEq(bands, preamp = null)
  }

  override suspend fun push(
    slot: Int,
    plan: EqPushPlan,
  ): PushResult {
    plan.bands.take(FiioBluetoothCodec.BAND_COUNT).forEachIndexed { index, band ->
      // Not every firmware confirms a band, so a missing answer is no error.
      exchange(
        FiioBluetoothCodec.writeBand(index, band),
        FiioBluetoothCodec.SET_BAND,
        CONFIRM_MS,
      )
      delay(GAP_MS)
    }
    return PushResult()
  }

  internal suspend fun ask(
    command: Command,
    payload: ByteArray,
    timeoutMs: Long = SHORT_MS,
  ): ByteArray? = exchange(FiioBluetoothCodec.frame(command, payload), command, timeoutMs)

  private suspend fun exchange(
    request: ByteArray,
    command: Command,
    timeoutMs: Long,
  ): ByteArray? {
    val stream = StreamBuffer()
    return link.request(0, request, timeoutMs) { chunk ->
      stream.append(chunk.data)
      var frame = FiioBluetoothCodec.nextFrame(stream)
      while (frame != null && !FiioBluetoothCodec.answers(frame, command)) {
        frame = FiioBluetoothCodec.nextFrame(stream)
      }
      frame
    }
  }

  private companion object {
    const val GREETING_MS = 2_000L
    const val BANDS_MS = 6_000L
    const val CONFIRM_MS = 2_000L
    const val SHORT_MS = 3_000L
    const val GAP_MS = 50L
  }
}

/** FiiO EH11, EH13 over classic Bluetooth. */
class FiioSppHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : FiioBluetoothHandler(link, model, emptySet())

/** FiiO devices over Bluetooth LE. */
class FiioBleHandler(
  link: DeviceLink,
  model: ResolvedModel,
) : FiioBluetoothHandler(link, model, setOf(Extra.EQ_ENABLED, Extra.BATTERY)) {
  override suspend fun activeSlot(): ActiveSlot = ActiveSlot(null, readEnabled())

  override suspend fun readExtras(): DeviceExtrasState =
    DeviceExtrasState(
      eqEnabled = readEnabled(),
      batteryPct =
        ask(FiioBluetoothCodec.BATTERY, bytes(1))
          ?.takeIf { it.size >= 9 }
          ?.u8(VALUE_AT)
          ?.takeIf { it in 0..100 },
    )

  override suspend fun apply(
    change: ExtraChange,
    activeSlot: Int?,
  ) {
    if (change !is ExtraChange.EqEnabled) return super.apply(change, activeSlot)
    ask(FiioBluetoothCodec.SET_ENABLED, bytes(1, if (change.enabled) 1 else 0))
  }

  private suspend fun readEnabled(): Boolean? =
    ask(FiioBluetoothCodec.GET_ENABLED, bytes(1))
      ?.takeIf { it.size >= 9 }
      ?.let { it.u8(VALUE_AT) == 1 }

  private companion object {
    const val VALUE_AT = 7
  }
}
