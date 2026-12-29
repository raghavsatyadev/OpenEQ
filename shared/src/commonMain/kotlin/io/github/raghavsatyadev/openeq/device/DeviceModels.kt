package io.github.raghavsatyadev.openeq.device

import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.FilterType

enum class ConnectionType(val label: String) {
  USB_HID("USB"),
  USB_SERIAL("USB serial"),
  BLUETOOTH_SPP("Bluetooth"),
  BLUETOOTH_BLE("Bluetooth LE"),
  NETWORK("Network"),
}

/** Every protocol OpenEQ speaks. The names are saved in device history: never rename them. */
enum class HandlerId(val label: String) {
  WALKPLAY_HID("Walkplay"),
  FIIO_HID("FiiO"),
  KT_MICRO_HID("KT Micro"),
  MOONDROP_HID("Moondrop"),
  MOONDROP_OLD_HID("Moondrop (older)"),
  QUDELIX_HID("Qudelix"),
  FOSI_HID("Fosi Audio"),
  TOPPING_HID("Topping"),
  CONEXANT_HID("Conexant"),
  JDS_LABS_SERIAL("JDS Labs"),
  FIIO_SERIAL("FiiO USB serial"),
  FIIO_SPP("FiiO Bluetooth"),
  NOTHING_SERIAL("Nothing"),
  EARFUN_SERIAL("EarFun"),
  EDIFIER_SERIAL("Edifier"),
  AIROHA_SERIAL("Airoha"),
  MOONDROP_EDGE_SERIAL("Moondrop Edge"),
  RITA_SERIAL("Tanchjim Rita"),
  WALKPLAY_BLE("Walkplay LE"),
  FIIO_BLE("FiiO LE"),
  AIROHA_BLE("Airoha LE"),
  WIIM_NETWORK("WiiM"),
  LUXSIN_NETWORK("Luxsin"),
}

/**
 * Something a scan found. [candidates] has more than one name when the link cannot tell models
 * apart (Bluetooth serial ports mostly); the user then picks one before connecting.
 */
data class DeviceDescriptor(
  /** Stable across reconnects, so history can recognise the device. */
  val key: String,
  val name: String,
  val manufacturer: String,
  val connection: ConnectionType,
  val vendorId: Int? = null,
  val productId: Int? = null,
  /** Transport path: HID path, COM port, Bluetooth address or IP address. */
  val address: String,
  val handler: HandlerId? = null,
  val candidates: List<String> = emptyList(),
  val experimental: Boolean = false,
) {
  val needsModelChoice: Boolean
    get() = handler == null && candidates.size > 1
}

data class DeviceSlot(
  val id: Int,
  val name: String,
)

/** What the hardware accepts. [types] are the filter types it can really run. */
data class DeviceConstraints(
  val minGain: Double,
  val maxGain: Double,
  val maxFilters: Int,
  val minQ: Double = 0.1,
  val maxQ: Double = 10.0,
  val types: Set<FilterType> = setOf(FilterType.PK),
  /** The device lowers its own level, so OpenEQ sends no preamp. */
  val deviceHandlesPregain: Boolean = false,
  val supportsManualGlobalGain: Boolean = false,
  /** False: the device never reports its EQ back, so what it holds is unknown. */
  val supportsRead: Boolean = true,
  val writeOnly: Boolean = false,
)

/** Which hardware switches the connected device has. */
data class DeviceExtrasSupport(
  val eqEnabled: Boolean = false,
  val dacFilters: List<String> = emptyList(),
  val gainMode: Boolean = false,
  val balance: Boolean = false,
  val micGain: Boolean = false,
  val micGainRange: ClosedFloatingPointRange<Double> = -15.0..15.0,
  val denoise: Boolean = false,
  val battery: Boolean = false,
  /** Mode value to label, e.g. 0 to "Class H". */
  val dacModes: List<DeviceSlot> = emptyList(),
  val outputGain: Boolean = false,
) {
  val any: Boolean
    get() =
      eqEnabled || dacFilters.isNotEmpty() || gainMode || balance || micGain || denoise || battery ||
        dacModes.isNotEmpty() || outputGain
}

/** Null means the device did not report the value. */
data class DeviceExtrasState(
  val eqEnabled: Boolean? = null,
  /** Index into [DeviceExtrasSupport.dacFilters]. */
  val dacFilter: Int? = null,
  /** True is the high gain position. */
  val gainMode: Boolean? = null,
  /** Negative is left, positive is right, in the device's own steps. */
  val balance: Int? = null,
  val micGain: Double? = null,
  val denoise: Boolean? = null,
  val batteryPct: Int? = null,
  val dacMode: Int? = null,
)

/** One change to the hardware switches. */
sealed interface ExtraChange {
  data class EqEnabled(val enabled: Boolean) : ExtraChange

  data class DacFilter(val index: Int) : ExtraChange

  data class GainMode(val high: Boolean) : ExtraChange

  data class Balance(val value: Int) : ExtraChange

  data class MicGain(val db: Double) : ExtraChange

  data class Denoise(val enabled: Boolean) : ExtraChange

  data class DacMode(val mode: Int) : ExtraChange

  /** The device's own global gain, without touching its bands. */
  data class OutputGain(val db: Double) : ExtraChange
}

data class ConnectedDeviceSession(
  val device: DeviceDescriptor,
  val handler: HandlerId,
  val constraints: DeviceConstraints,
  val slots: List<DeviceSlot>,
  /** Slot ids OpenEQ may write to. */
  val writableSlots: List<Int>,
  /** Null when the EQ is off or the device does not say. */
  val activeSlot: Int?,
  /** What the active slot holds; null when the device cannot be read. */
  val bands: List<EqBand>?,
  val preamp: Double?,
  val extrasSupport: DeviceExtrasSupport,
  val extras: DeviceExtrasState,
  /** Never confirmed on real hardware by the protocol's authors. */
  val experimental: Boolean,
  /** The device restarts its USB link after a save. */
  val disconnectsOnSave: Boolean,
  /** Per-slot pre-edit backups captured on first read so Restore Backup always targets the right slot. */
  val slotBandBackups: Map<Int, List<EqBand>> = emptyMap(),
  val slotPreampBackups: Map<Int, Double?> = emptyMap(),
  val sendsPreamp: Boolean = true,
) {
  val restoreTargetSlot: Int?
    get() =
      activeSlot?.takeIf { it in writableSlots && it in slotBandBackups }
        ?: writableSlots.firstOrNull { it in slotBandBackups }

  val initialBands: List<EqBand>?
    get() = restoreTargetSlot?.let { slotBandBackups[it] }

  val initialPreamp: Double?
    get() {
      val slot = restoreTargetSlot ?: return null
      return if (slot in slotBandBackups) slotPreampBackups[slot] else null
    }
}

sealed interface HardwareLinkState {
  data object Disconnected : HardwareLinkState

  data class Connecting(val device: DeviceDescriptor) : HardwareLinkState

  data class Connected(val session: ConnectedDeviceSession) : HardwareLinkState

  /** Reading, writing or switching; [session] is the state before it. */
  data class Busy(
    val session: ConnectedDeviceSession,
    val action: String,
  ) : HardwareLinkState

  data class Failed(
    val device: DeviceDescriptor?,
    val message: String,
  ) : HardwareLinkState
}
