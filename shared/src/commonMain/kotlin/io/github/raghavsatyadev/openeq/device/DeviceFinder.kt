package io.github.raghavsatyadev.openeq.device

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.DeviceTransport
import io.github.raghavsatyadev.openeq.device.transport.TransportStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything found so far, and which kinds of connection can be used right now. */
data class DeviceScan(
  val devices: List<DeviceDescriptor> = emptyList(),
  val statuses: Map<ConnectionType, TransportStatus> = emptyMap(),
  val scanning: Set<ConnectionType> = emptySet(),
)

/** Looks for devices on every transport and keeps the USB list current. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DeviceFinder internal constructor(
  private val transports: List<DeviceTransport>,
  private val scope: CoroutineScope,
) {
  private val _state = MutableStateFlow(DeviceScan())
  val state: StateFlow<DeviceScan> = _state.asStateFlow()

  /** Scans again whenever something is plugged in or out. */
  internal fun watch() {
    for (transport in transports) {
      scope.launch {
        transport.changes.debounce(SETTLE_MS).collect { scan(setOf(transport.type)) }
      }
    }
  }

  /**
   * Scans [types] side by side. Bluetooth LE takes a few seconds and may need permissions, so the
   * default leaves it out.
   */
  suspend fun scan(types: Set<ConnectionType> = instantTypes) = coroutineScope {
    val chosen = transports.filter { it.type in types }
    val busy = chosen.map { it.type }.toSet()
    _state.update { it.copy(scanning = it.scanning + busy) }
    chosen.map { async { scan(it) } }.awaitAll()
    Unit
  }

  private suspend fun scan(transport: DeviceTransport) {
    var found = emptyList<DeviceDescriptor>()
    var status: TransportStatus? = null
    try {
      status = transport.status()
      if (status == TransportStatus.Ready) found = transport.scan()
    } catch (e: DeviceLinkException) {
      status = TransportStatus.Unavailable(e.message.orEmpty())
      DiagnosticsManager.log(LogLevel.WARN, TAG, "Scan of ${transport.type} failed", e)
    } finally {
      _state.update { old ->
        old.copy(
          devices =
            (old.devices.filter { it.connection != transport.type } + found).sortedWith(
              compareBy({ it.connection }, { it.name.lowercase() })
            ),
          statuses = if (status == null) old.statuses else old.statuses + (transport.type to status),
          scanning = old.scanning - transport.type,
        )
      }
    }
  }

  companion object {
    /** Connections that list their devices at once. */
    val instantTypes =
      setOf(ConnectionType.USB_HID, ConnectionType.USB_SERIAL, ConnectionType.BLUETOOTH_SPP)

    private const val TAG = "DeviceFinder"
    private const val SETTLE_MS = 400L
  }
}
