package io.github.raghavsatyadev.openeq.device

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.device.catalog.DeviceCatalog
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.catalog.bleCatalog
import io.github.raghavsatyadev.openeq.device.protocol.ActiveSlot
import io.github.raghavsatyadev.openeq.device.protocol.DeviceEq
import io.github.raghavsatyadev.openeq.device.protocol.DeviceHandler
import io.github.raghavsatyadev.openeq.device.transport.DeviceLinkException
import io.github.raghavsatyadev.openeq.device.transport.LinkClosedException
import io.github.raghavsatyadev.openeq.dsp.EqBand
import kotlin.math.abs

/** The protocol and limits of [device]; [modelName] is the user's pick when the link cannot tell. */
internal fun resolveModel(
  device: DeviceDescriptor,
  modelName: String?,
): ResolvedModel? =
  when (device.connection) {
    ConnectionType.USB_HID ->
      DeviceCatalog.resolveHid(device.vendorId ?: 0, device.productId ?: 0, device.name)
    ConnectionType.USB_SERIAL -> DeviceCatalog.resolveSerial(device.name)
    ConnectionType.BLUETOOTH_SPP ->
      (modelName ?: device.candidates.singleOrNull())?.let(DeviceCatalog::resolveSerial)
    ConnectionType.BLUETOOTH_BLE ->
      bleCatalog
        .firstOrNull { it.handler == device.handler }
        ?.let { DeviceCatalog.resolveBle(it, device.name) }
    ConnectionType.NETWORK -> DeviceCatalog.resolveNetwork(device.name)
  }

/** Reads what a connected device says about itself. Nothing here writes to it. */
internal class SessionReader(
  private val device: DeviceDescriptor,
  private val handler: DeviceHandler,
) {
  private val warnings = mutableListOf<String>()

  /** What could not be read since the last call, in words for the user. */
  fun takeWarnings(): List<String> = warnings.toList().also { warnings.clear() }

  suspend fun read(): ConnectedDeviceSession {
    val names = attempt("its presets") { handler.slotNames() }
    val active = attempt("the active preset") { handler.activeSlot() } ?: ActiveSlot(null)
    val eq = if (reads) attempt("its EQ") { handler.pull(active.id) } else null
    val extras = readExtras(active, DeviceExtrasState())
    val model = handler.model
    val writable = writableSlots(names, active.id)
    return ConnectedDeviceSession(
      device = device,
      handler = model.handler,
      constraints = model.constraints,
      slots = (names ?: model.slots).ifEmpty { writable.map { DeviceSlot(it, "Slot $it") } },
      writableSlots = writable,
      activeSlot = active.id,
      bands = eq?.bands,
      preamp = eq?.preamp,
      extrasSupport = handler.extrasSupport,
      extras = extras,
      experimental = model.config.experimental == true,
      disconnectsOnSave = model.config.disconnectOnSave == true,
    )
  }

  /** [old] with the active slot, and what it holds, read again. */
  suspend fun refresh(old: ConnectedDeviceSession): ConnectedDeviceSession {
    val names = attempt("its presets") { handler.slotNames() }
    val active = attempt("the active preset") { handler.activeSlot() } ?: ActiveSlot(old.activeSlot)
    val eq = if (reads) attempt("its EQ") { handler.pull(active.id) } else null
    return old.copy(
      slots = names ?: old.slots,
      writableSlots = if (names == null) old.writableSlots else writableSlots(names, active.id),
      activeSlot = active.id,
      bands = eq?.bands,
      preamp = eq?.preamp,
      extras = old.extras.copy(eqEnabled = active.enabled ?: old.extras.eqEnabled),
    )
  }

  /** [expected] is what the switches should show; the device's own answers win over it. */
  suspend fun readExtras(
    active: ActiveSlot,
    expected: DeviceExtrasState,
  ): DeviceExtrasState {
    val read =
      if (handler.extrasSupport.any) attempt("its settings") { handler.readExtras() } else null
    return DeviceExtrasState(
      eqEnabled = active.enabled ?: read?.eqEnabled ?: expected.eqEnabled,
      dacFilter = read?.dacFilter ?: expected.dacFilter,
      gainMode = read?.gainMode ?: expected.gainMode,
      balance = read?.balance ?: expected.balance,
      micGain = read?.micGain ?: expected.micGain,
      denoise = read?.denoise ?: expected.denoise,
      batteryPct = read?.batteryPct ?: expected.batteryPct,
      dacMode = read?.dacMode ?: expected.dacMode,
    )
  }

  private val reads: Boolean
    get() = handler.model.constraints.supportsRead

  /** Presets a device lists itself are the user's own; without a list the catalog decides. */
  private fun writableSlots(
    names: List<DeviceSlot>?,
    active: Int?,
  ): List<Int> {
    val model = handler.model
    return when {
      names == null -> model.writableSlots
      model.config.profileSwitch == false -> listOfNotNull(active)
      else -> names.map { it.id }
    }
  }

  private suspend fun <T> attempt(
    what: String,
    read: suspend () -> T?,
  ): T? =
    try {
      read()
    } catch (e: LinkClosedException) {
      throw e
    } catch (e: DeviceLinkException) {
      DiagnosticsManager.log(LogLevel.WARN, "SessionReader", "${device.name}: $what", e)
      warnings += "The device did not report $what"
      null
    }
}

internal fun DeviceExtrasState.after(change: ExtraChange): DeviceExtrasState =
  when (change) {
    is ExtraChange.EqEnabled -> copy(eqEnabled = change.enabled)
    is ExtraChange.DacFilter -> copy(dacFilter = change.index)
    is ExtraChange.GainMode -> copy(gainMode = change.high)
    is ExtraChange.Balance -> copy(balance = change.value)
    is ExtraChange.MicGain -> copy(micGain = change.db)
    is ExtraChange.Denoise -> copy(denoise = change.enabled)
    is ExtraChange.DacMode -> copy(dacMode = change.mode)
    is ExtraChange.OutputGain -> this
  }

/** Whether the device holds what was sent, within the rounding every protocol does. */
internal fun matches(
  sent: List<EqBand>,
  read: DeviceEq,
): Boolean {
  // Order can differ, and empty bands come back in many shapes.
  val left = read.bands.filter { it.isAudible }.toMutableList()
  for (band in sent.filter { it.isAudible }) {
    val twin =
      left.firstOrNull {
        it.type == band.type &&
          abs(it.freq - band.freq) <= maxOf(2.0, band.freq * 0.02) &&
          abs(it.gain - band.gain) <= 0.3 &&
          abs(it.q - band.q) <= maxOf(0.05, band.q * 0.08)
      } ?: return false
    left -= twin
  }
  return left.isEmpty()
}
