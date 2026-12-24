package io.github.raghavsatyadev.openeq.device.transport

import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.HandlerId
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Whether a connection type can be used right now, and what is missing if not. */
sealed interface TransportStatus {
  data object Ready : TransportStatus

  /** Bluetooth off, no adapter, no USB host support. */
  data class Unavailable(val reason: String) : TransportStatus

  /** Android runtime permissions the user has to grant first. */
  data class PermissionNeeded(val permissions: List<String>) : TransportStatus
}

/** Finds and opens devices of one kind of connection. */
interface DeviceTransport {
  val type: ConnectionType

  /** Fires when something was plugged in or out. */
  val changes: Flow<Unit>
    get() = emptyFlow()

  suspend fun status(): TransportStatus

  /** Devices found now. Bluetooth LE listens for a few seconds first. */
  suspend fun scan(): List<DeviceDescriptor>

  /** Opens [device]; [model] tells the link which reports or services it needs. */
  suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink

  /** Stops listening for devices. */
  fun close() = Unit
}

/** The report ids each HID protocol writes to, so the right HID interface can be picked. */
fun ResolvedModel.hidReportIds(): List<Int> =
  when (handler) {
    HandlerId.FIIO_HID -> listOf(config.reportId ?: 7)
    HandlerId.FOSI_HID -> listOf(config.reportId ?: 1)
    HandlerId.TOPPING_HID -> listOf(config.reportId ?: 0)
    HandlerId.CONEXANT_HID -> listOf(1)
    HandlerId.QUDELIX_HID -> listOf(8, 7)
    else -> listOf(0x4B)
  }

internal fun hidKey(
  vendorId: Int,
  productId: Int,
  name: String,
  serial: String?,
): String = "hid:${vendorId.toString(16)}:${productId.toString(16)}:${serial.orEmpty()}:$name"
