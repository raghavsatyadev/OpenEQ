package io.github.raghavsatyadev.openeq.device.transport

import com.juul.kable.Characteristic
import com.juul.kable.DiscoveredCharacteristic
import com.juul.kable.Peripheral
import com.juul.kable.State
import com.juul.kable.WriteType
import com.juul.kable.indicate
import com.juul.kable.notify
import com.juul.kable.write
import com.juul.kable.writeWithoutResponse
import io.github.raghavsatyadev.openeq.device.catalog.BleGatt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** One write characteristic and the notifications that answer it. */
internal class BleLink
private constructor(
  private val peripheral: Peripheral,
  private val target: Characteristic,
  private val writeType: WriteType,
) : DeviceLink() {
  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) {
    try {
      withTimeout(WRITE_MS) { peripheral.write(target, data, writeType) }
    } catch (_: TimeoutCancellationException) {
      throw NoReplyException("the Bluetooth write was not confirmed")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (peripheral.state.value is State.Disconnected) markClosed()
      throw if (isClosed) LinkClosedException(e)
      else DeviceLinkException("The Bluetooth write failed", e)
    }
  }

  override suspend fun close() {
    markClosed()
    release(peripheral)
  }

  private suspend fun subscribe(
    scope: CoroutineScope,
    sources: List<Characteristic>,
  ) {
    for (source in sources) {
      val ready = CompletableDeferred<Unit>()
      scope.launch {
        peripheral
          .observe(source) { ready.complete(Unit) }
          .catch { err ->
            if (!ready.completeExceptionally(err)) markClosed()
          }
          .collect { deliver(0, it) }
      }
      withTimeoutOrNull(SUBSCRIBE_MS) { ready.await() }
        ?: throw NoReplyException("Bluetooth notifications could not be turned on")
    }
    scope.launch {
      peripheral.state.first { it is State.Disconnected }
      markClosed()
    }
  }

  companion object {
    suspend fun connect(
      peripheral: Peripheral,
      gatt: BleGatt,
    ): DeviceLink {
      try {
        val scope =
          withTimeoutOrNull(CONNECT_MS) { peripheral.connect() }
            ?: throw NoReplyException("the Bluetooth connection timed out")
        val characteristics =
          peripheral.services.value
            .orEmpty()
            .filter { it.serviceUuid.toString().lowercase() in gatt.services }
            .flatMap { it.characteristics }
        val pick = if (gatt.writeUuid == null) search(characteristics) else named(characteristics, gatt)
        if (pick == null) throw DeviceLinkException("The device has no EQ service")
        return BleLink(peripheral, pick.target, pick.writeType).also {
          it.subscribe(scope, pick.sources)
        }
      } catch (e: Throwable) {
        release(peripheral)
        if (e is CancellationException || e is DeviceLinkException) throw e
        throw DeviceLinkException("The Bluetooth connection failed", e)
      }
    }

    private class Pick(
      val target: DiscoveredCharacteristic,
      val writeType: WriteType,
      val sources: List<DiscoveredCharacteristic>,
    )

    private fun named(
      all: List<DiscoveredCharacteristic>,
      gatt: BleGatt,
    ): Pick? {
      val target = all.firstOrNull { it.id == gatt.writeUuid } ?: return null
      val source = all.firstOrNull { it.id == gatt.notifyUuid } ?: return null
      val quick = target.properties.writeWithoutResponse
      return Pick(
        target,
        if (quick) WriteType.WithoutResponse else WriteType.WithResponse,
        listOf(source),
      )
    }

    /** WalkPlay chips differ in layout: AB02 first, then FF20, then whatever fits. */
    private fun search(all: List<DiscoveredCharacteristic>): Pick? {
      val both = all.filter { it.canWrite && it.canNotify }
      val target =
        both.firstOrNull { it.id.startsWith("0000ab02") }
          ?: both.firstOrNull { it.id.startsWith("0000ff20") }
          ?: both.firstOrNull()
          ?: return null
      val extra = all.filter { it !== target && it.canNotify && it.id.startsWith("0000ab01") }
      return Pick(
        target,
        if (target.properties.write) WriteType.WithResponse else WriteType.WithoutResponse,
        listOf(target) + extra,
      )
    }

    private val DiscoveredCharacteristic.id: String
      get() = characteristicUuid.toString().lowercase()

    private val DiscoveredCharacteristic.canWrite: Boolean
      get() = properties.write || properties.writeWithoutResponse

    private val DiscoveredCharacteristic.canNotify: Boolean
      get() = properties.notify || properties.indicate

    private suspend fun release(peripheral: Peripheral) {
      withContext(NonCancellable) {
        withTimeoutOrNull(CLOSE_MS) { runCatching { peripheral.disconnect() } }
      }
      peripheral.scope.cancel()
    }

    private const val CONNECT_MS = 20_000L
    private const val SUBSCRIBE_MS = 5_000L
    private const val WRITE_MS = 5_000L
    private const val CLOSE_MS = 5_000L
  }
}
