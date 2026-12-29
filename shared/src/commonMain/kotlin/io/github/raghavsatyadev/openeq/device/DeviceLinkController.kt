package io.github.raghavsatyadev.openeq.device

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.device.protocol.ActiveSlot
import io.github.raghavsatyadev.openeq.device.protocol.DeviceEq
import io.github.raghavsatyadev.openeq.device.protocol.DeviceHandler
import io.github.raghavsatyadev.openeq.device.protocol.EqPushPlan
import io.github.raghavsatyadev.openeq.device.protocol.UnsupportedByDevice
import io.github.raghavsatyadev.openeq.device.protocol.createHandler
import io.github.raghavsatyadev.openeq.device.transport.DeviceLink
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.DeviceTransport
import io.github.raghavsatyadev.openeq.device.transport.TransportStatus
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** How a request to the device ended. Texts are written for the user. */
sealed interface DeviceResult {
  data class Done(val warnings: List<String> = emptyList()) : DeviceResult

  data class Failed(val message: String) : DeviceResult
}

/**
 * The one place that talks to hardware. Requests run one after another in [scope], so leaving a
 * screen never cuts a flash write short.
 *
 * [connect] and [refresh] only read. The device changes on [push], [selectSlot] and [update].
 */
class DeviceLinkController(
  private val transports: List<DeviceTransport>,
  private val scope: CoroutineScope,
  /** Runs after each connection, with the model name the user picked, if any. */
  private val onConnected: suspend (ConnectedDeviceSession, String?) -> Unit = { _, _ -> },
) {
  val finder = DeviceFinder(transports, scope)

  private val _state = MutableStateFlow<HardwareLinkState>(HardwareLinkState.Disconnected)
  val state: StateFlow<HardwareLinkState> = _state.asStateFlow()

  /** Held by the request that is using the device. */
  private val lock = Mutex()
  private val packets = PacketLog()
  private var open: OpenDevice? = null
  private var opening: Deferred<DeviceResult>? = null

  /** Starts watching for devices being plugged in and out. Call once. */
  fun start() {
    finder.watch()
    scope.launch { finder.scan(setOf(ConnectionType.USB_HID, ConnectionType.USB_SERIAL)) }
  }

  /** Connects and reads the active preset. [modelName] answers [DeviceDescriptor.needsModelChoice]. */
  suspend fun connect(
    device: DeviceDescriptor,
    modelName: String? = null,
  ): DeviceResult {
    opening?.cancel()
    val job = scope.async { lock.withLock { openLocked(device, modelName) } }
    opening = job
    return try {
      job.await()
    } catch (e: CancellationException) {
      currentCoroutineContext().ensureActive()
      DeviceResult.Failed("The connection was cancelled")
    }
  }

  /** Also cancels a connection that is still being made; waits for a running write. */
  suspend fun disconnect() {
    opening?.cancel()
    inScope {
      closeLocked()
      _state.value = HardwareLinkState.Disconnected
      DeviceResult.Done()
    }
  }

  /** Reads the active preset again. */
  suspend fun refresh(): DeviceResult = request("Reading") { device, session ->
    device.reader.refresh(session)
  }

  /**
   * Fits the EQ to the device, writes it to [slot] (default: the active one if it can be written)
   * and saves it there. [activate] also makes the device play that slot.
   */
  suspend fun push(
    bands: List<EqBand>,
    preamp: Double,
    slot: Int? = null,
    activate: Boolean = false,
  ): DeviceResult = request("Saving") { device, session ->
    val target =
      slot
        ?: session.activeSlot?.takeIf { it in session.writableSlots }
        ?: session.writableSlots.firstOrNull()
    if (target == null || target !in session.writableSlots) {
      throw DeviceLinkException("This preset cannot be changed. Pick a custom one")
    }
    val plan = EqPushPlan.of(bands, preamp, session.constraints)
    device.warnings += plan.warnings
    if (!device.handler.sendsPreamp && plan.preamp < 0) {
      device.warnings += "This device has no preamp, so loud boosts may distort"
    }
    val result = device.handler.push(target, plan)
    device.warnings += result.warnings
    if (result.disconnects) {
      device.warnings += "The device restarts to save the EQ"
      comeBack(device, session)
      return@request session
    }
    if (activate && session.activeSlot != target) device.select(target)
    check(device, session, target, plan)
  }

  /** Restores the pre-edit EQ snapshot captured for the target writable slot. */
  suspend fun restoreOriginal(): DeviceResult {
    val session = (_state.value as? HardwareLinkState.Connected)?.session
      ?: return DeviceResult.Failed("No device is connected")
    val slot = session.restoreTargetSlot
      ?: return DeviceResult.Failed("No pre-edit backup was read for a writable slot")
    val original = session.slotBandBackups[slot]
      ?: return DeviceResult.Failed("No pre-edit backup was read for slot $slot")
    return push(original, session.slotPreampBackups[slot] ?: 0.0, slot = slot, activate = false)
  }

  /** Clears the target slot to flat 0 dB bands (safe panic reset). */
  suspend fun resetFlat(slot: Int? = null): DeviceResult {
    val session = (_state.value as? HardwareLinkState.Connected)?.session
      ?: return DeviceResult.Failed("No device is connected")
    val flat = List(session.constraints.maxFilters.coerceAtLeast(1)) { EqBand.Reset }
    return push(flat, 0.0, slot = slot, activate = false)
  }

  /** Makes the device play [slot] and reads what it holds (recording first-seen backup for [slot]). */
  suspend fun selectSlot(slot: Int): DeviceResult = request("Switching") { device, session ->
    device.handler.selectSlot(slot)
    device.lastSlot = slot
    val refreshed = device.reader.refresh(session)
    val slotKey = refreshed.activeSlot ?: slot
    if (refreshed.bands != null && slotKey !in refreshed.slotBandBackups) {
      refreshed.copy(
        slotBandBackups = refreshed.slotBandBackups + (slotKey to refreshed.bands),
        slotPreampBackups = refreshed.slotPreampBackups + (slotKey to refreshed.preamp),
      )
    } else {
      refreshed
    }
  }

  /** Changes one hardware switch and reads the switches back. */
  suspend fun update(change: ExtraChange): DeviceResult = request("Updating") { device, session ->
    device.handler.apply(change, session.activeSlot ?: device.lastSlot)
    val active =
      if (change is ExtraChange.EqEnabled) device.handler.activeSlot()
      else ActiveSlot(session.activeSlot, session.extras.eqEnabled)
    session.copy(
      activeSlot = active.id,
      extras = device.reader.readExtras(active, session.extras.after(change)),
    )
  }

  /** Closes the device and every transport; the controller cannot be used after this. */
  suspend fun shutdown() {
    disconnect()
    transports.forEach { it.close() }
  }

  private suspend fun openLocked(
    device: DeviceDescriptor,
    modelName: String?,
    preservedBandBackups: Map<Int, List<EqBand>> = emptyMap(),
    preservedPreampBackups: Map<Int, Double?> = emptyMap(),
  ): DeviceResult {
    closeLocked()
    packets.clear()
    _state.value = HardwareLinkState.Connecting(device)
    var link: DeviceLink? = null
    try {
      val model =
        resolveModel(device, modelName) ?: throw DeviceLinkException("Choose the model first")
      val transport =
        transports.firstOrNull { it.type == device.connection }
          ?: throw DeviceLinkException("${device.connection.label} is not available here")
      when (val status = transport.status()) {
        TransportStatus.Ready -> Unit
        is TransportStatus.Unavailable -> throw DeviceLinkException(status.reason)
        is TransportStatus.PermissionNeeded ->
          throw DeviceLinkException("${device.connection.label} needs your permission first")
      }
      link = transport.open(device, model)
      link.trace = packets::add
      val handler = createHandler(link, model)
      val heartbeat = handler.heartbeatMs?.let { beat(handler, it) }
      val opened = OpenDevice(device, modelName, link, handler, SessionReader(device, handler), heartbeat)
      open = opened
      link.onClosed = { scope.launch { lost(opened) } }
      handler.prepare()
      val readSession = opened.reader.read()
      val initialSlot = readSession.activeSlot ?: 0
      val bandBackups =
        if (preservedBandBackups.isNotEmpty()) preservedBandBackups
        else if (readSession.bands != null) mapOf(initialSlot to readSession.bands)
        else emptyMap()
      val preampBackups =
        if (preservedPreampBackups.isNotEmpty()) preservedPreampBackups
        else if (readSession.bands != null) mapOf(initialSlot to readSession.preamp)
        else emptyMap()
      val session =
        readSession.copy(
          slotBandBackups = bandBackups,
          slotPreampBackups = preampBackups,
          sendsPreamp = handler.sendsPreamp && !readSession.constraints.deviceHandlesPregain,
        )
      opened.lastSlot = session.activeSlot
      _state.value = HardwareLinkState.Connected(session)
      log("Connected to ${device.name} (${model.handler}, group ${model.group}, slot ${session.activeSlot})")
      scope.launch { onConnected(session, modelName) }
      return DeviceResult.Done(opened.reader.takeWarnings())
    } catch (e: Throwable) {
      withContext(NonCancellable) {
        closeLocked()
        link?.close()
      }
      if (e is CancellationException) {
        _state.value = HardwareLinkState.Disconnected
        throw e
      }
      val message = explain(e, "Connecting to ${device.name}")
      _state.value = HardwareLinkState.Failed(device, message)
      return DeviceResult.Failed(message)
    }
  }

  private suspend fun request(
    action: String,
    block: suspend (OpenDevice, ConnectedDeviceSession) -> ConnectedDeviceSession,
  ): DeviceResult = inScope {
    val device = open
    val before = (_state.value as? HardwareLinkState.Connected)?.session
    if (device == null || before == null) return@inScope DeviceResult.Failed("No device is connected")
    device.warnings.clear()
    _state.value = HardwareLinkState.Busy(before, action)
    try {
      val after = block(device, before)
      if (open === device) _state.value = HardwareLinkState.Connected(after)
      DeviceResult.Done((device.warnings + device.reader.takeWarnings()).distinct())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val message = explain(e, "$action on ${device.descriptor.name}")
      if (device.link.isClosed) {
        closeLocked()
        _state.value = HardwareLinkState.Failed(device.descriptor, message)
      } else {
        _state.value = HardwareLinkState.Connected(before)
      }
      DeviceResult.Failed(message)
    }
  }

  /** What the device says after a save. It wins over what was sent, and differences are told. */
  private suspend fun check(
    device: OpenDevice,
    before: ConnectedDeviceSession,
    target: Int,
    plan: EqPushPlan,
  ): ConnectedDeviceSession {
    val after = device.reader.refresh(before)
    val plays = after.activeSlot == target || after.activeSlot == null
    val bands = after.bands
    return when {
      !plays -> after
      bands == null -> after.copy(bands = plan.bands, preamp = plan.preamp)
      else -> {
        if (!matches(plan.bands, DeviceEq(bands, after.preamp))) {
          device.warnings += "The device reports a different EQ than the one sent"
          log("Sent ${plan.bands}, read $bands", LogLevel.WARN)
        }
        after
      }
    }
  }

  private suspend fun OpenDevice.select(slot: Int) {
    try {
      handler.selectSlot(slot)
      lastSlot = slot
    } catch (_: UnsupportedByDevice) {
      warnings += "Switch the device to that preset to hear it"
    }
  }

  /** The device drops off the bus to save; connect again when it returns, preserving pre-edit backups. */
  private suspend fun comeBack(
    device: OpenDevice,
    priorSession: ConnectedDeviceSession,
  ) {
    closeLocked()
    _state.value = HardwareLinkState.Connecting(device.descriptor)
    val transport = transports.first { it.type == device.descriptor.connection }
    opening = scope.async {
      var found: DeviceDescriptor? = null
      var tries = 0
      while (found == null && tries++ < RETURN_TRIES) {
        delay(RETURN_WAIT_MS)
        found =
          try {
            transport.scan().firstOrNull { it.key == device.descriptor.key }
          } catch (_: DeviceLinkException) {
            null
          }
      }
      lock.withLock {
        if (found != null) {
          return@async openLocked(
            found,
            device.modelName,
            preservedBandBackups = priorSession.slotBandBackups,
            preservedPreampBackups = priorSession.slotPreampBackups,
          )
        }
        val message = "${device.descriptor.name} did not come back after saving. Plug it in again"
        _state.value = HardwareLinkState.Failed(device.descriptor, message)
        DeviceResult.Failed(message)
      }
    }
  }

  /** The device went away by itself. */
  private suspend fun lost(device: OpenDevice) = lock.withLock {
    if (open !== device) return@withLock
    log("${device.descriptor.name} disconnected")
    closeLocked()
    _state.value = HardwareLinkState.Disconnected
  }

  private suspend fun closeLocked() {
    val device = open ?: return
    open = null
    device.link.onClosed = null
    device.heartbeat?.cancel()
    withContext(NonCancellable) {
      try {
        device.handler.close()
      } catch (e: Exception) {
        log("Closing ${device.descriptor.name} failed", LogLevel.WARN, e)
      }
    }
  }

  private fun beat(
    handler: DeviceHandler,
    everyMs: Long,
  ): Job = scope.launch {
    while (true) {
      delay(everyMs)
      try {
        handler.heartbeat()
      } catch (_: DeviceLinkException) {
        // A dead link reports itself through onClosed.
      }
    }
  }

  /** Runs in [scope], so the caller's end does not stop a write halfway. */
  private suspend fun inScope(block: suspend () -> DeviceResult): DeviceResult =
    scope.async { lock.withLock { block() } }.await()

  private fun explain(
    e: Throwable,
    action: String,
  ): String {
    log("$action failed. Last packets:\n$packets", LogLevel.ERROR, e)
    if (e is DeviceLinkException) return e.message.orEmpty()
    DiagnosticsManager.recordNonFatal(TAG, "$action failed", e)
    return "Something went wrong with the device. The log has the details"
  }

  private fun log(
    message: String,
    level: LogLevel = LogLevel.INFO,
    error: Throwable? = null,
  ) = DiagnosticsManager.log(level, TAG, message, error)

  private class OpenDevice(
    val descriptor: DeviceDescriptor,
    val modelName: String?,
    val link: DeviceLink,
    val handler: DeviceHandler,
    val reader: SessionReader,
    val heartbeat: Job?,
  ) {
    val warnings = mutableListOf<String>()

    /** Where "EQ on" goes back to after the EQ was off. */
    var lastSlot: Int? = null
  }

  private companion object {
    const val TAG = "DeviceLink"
    const val RETURN_WAIT_MS = 1_000L
    const val RETURN_TRIES = 12
  }
}
