package io.github.raghavsatyadev.openeq

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.ai.TasteTunerService
import io.github.raghavsatyadev.openeq.audio.AudioDemoEngine
import io.github.raghavsatyadev.openeq.data.DeviceHistoryEntity
import io.github.raghavsatyadev.openeq.data.IemDatabase
import io.github.raghavsatyadev.openeq.data.OpenEqPrefs
import io.github.raghavsatyadev.openeq.data.OpenEqRepository
import io.github.raghavsatyadev.openeq.data.StorageUnavailableException
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.device.DeviceLinkController
import io.github.raghavsatyadev.openeq.device.DeviceResult
import io.github.raghavsatyadev.openeq.device.transport.DeviceTransport
import io.github.raghavsatyadev.openeq.device.transport.NetworkTransport
import io.github.raghavsatyadev.openeq.ui.StudioController
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Everything the screens need, made once per process. */
class OpenEqServices(
  val prefs: OpenEqPrefs,
  val repository: OpenEqRepository,
  val audio: AudioDemoEngine,
  transports: List<DeviceTransport>,
) {
  /** Outlives the screens, so a write to a device always finishes. */
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val link = DeviceLinkController(transports, scope, ::remember)
  val tasteTuner = TasteTunerService()
  val iemDatabase = IemDatabase()
  /** Process-scoped studio controller so Android rotation/unfold never wipes unsaved EQ edits. */
  val studio: StudioController by lazy { StudioController(this, scope) }

  /** Starts watching for USB devices. */
  fun start() = link.start()

  /** Connects to a streamer the user typed the [address] of. */
  suspend fun connectNetwork(
    address: String,
    modelName: String,
  ): DeviceResult {
    val device =
      NetworkTransport.describe(address, modelName)
        ?: return DeviceResult.Failed(NetworkTransport.ADDRESS_HELP)
    return link.connect(device)
  }

  suspend fun shutdown() {
    tasteTuner.close()
    audio.close()
    link.shutdown()
  }

  private suspend fun remember(
    session: ConnectedDeviceSession,
    modelName: String?,
  ) {
    val device = session.device
    try {
      repository.rememberDevice(
        DeviceHistoryEntity(
          deviceKey = device.key,
          name = device.name,
          manufacturer = device.manufacturer,
          connectionType = device.connection.name,
          vendorId = device.vendorId,
          productId = device.productId,
          address = device.address,
          handlerId = session.handler.name,
          lastSlot = session.activeSlot,
          lastConnectedAt = Clock.System.now().toEpochMilliseconds(),
          modelOverride = modelName,
        )
      )
    } catch (e: StorageUnavailableException) {
      // The device works without a history entry.
      DiagnosticsManager.log(LogLevel.WARN, "OpenEqServices", "Device not remembered", e)
    }
  }
}
