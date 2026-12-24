package io.github.raghavsatyadev.openeq.device.transport

import com.juul.kable.Advertisement
import com.juul.kable.Bluetooth
import com.juul.kable.ExperimentalKableApi
import com.juul.kable.Peripheral
import com.juul.kable.PeripheralBuilder
import com.juul.kable.Scanner
import com.juul.kable.UnmetRequirementException
import com.juul.kable.UnmetRequirementReason
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.BleFamily
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.catalog.bleCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** What only the platform knows about Bluetooth LE. */
interface BleHost {
  /** What is missing before a scan (permissions, adapter off), or null when all is well. */
  fun problem(): TransportStatus? = null

  /** Asks for longer packets where the system does not do so by itself. */
  fun configure(builder: PeripheralBuilder) = Unit
}

/** Headphones and dongles that take their EQ over Bluetooth LE. */
@OptIn(ExperimentalKableApi::class)
class BleTransport(private val host: BleHost = object : BleHost {}) : DeviceTransport {
  override val type = ConnectionType.BLUETOOTH_BLE

  private val seenLock = kotlinx.coroutines.sync.Mutex()
  private val seen = mutableMapOf<String, Advertisement>()

  override suspend fun status(): TransportStatus =
    host.problem()
      ?: try {
        if (Bluetooth.isSupported()) TransportStatus.Ready
        else TransportStatus.Unavailable("This device has no Bluetooth LE")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        // The desktop build loads a native library here; without it only LE is lost.
        TransportStatus.Unavailable(reason(e))
      }

  override suspend fun scan(): List<DeviceDescriptor> {
    seenLock.withLock { seen.clear() }
    val found = LinkedHashMap<String, DeviceDescriptor>()
    listen(SCAN_MS) { ad ->
      describe(ad)?.let { found[it.address] = it }
      false
    }
    return found.values.toList()
  }

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink {
    val family =
      bleCatalog.firstOrNull { it.handler == model.handler }
        ?: throw DeviceLinkException("${model.name} has no Bluetooth LE profile")
    val advertisement =
      seenLock.withLock { seen[device.address] }
        ?: listen(FIND_MS) { it.identifier.toString() == device.address }
        ?: throw DeviceLinkException("${device.name} is not in range or already connected")
    return BleLink.connect(Peripheral(advertisement) { host.configure(this) }, family.gatt)
  }

  /** Listens for at most [millis] and returns the advertisement [until] accepts, if any. */
  private suspend fun listen(
    millis: Long,
    until: (Advertisement) -> Boolean,
  ): Advertisement? =
    try {
      withTimeoutOrNull(millis) {
        Scanner().advertisements.first { ad ->
          if (familyOf(ad) != null) seenLock.withLock { seen[ad.identifier.toString()] = ad }
          until(ad)
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      throw DeviceLinkException(reason(e), e)
    }

  private fun describe(ad: Advertisement): DeviceDescriptor? {
    val family = familyOf(ad) ?: return null
    val address = ad.identifier.toString()
    val name = ad.displayName() ?: "${family.manufacturer} device"
    return DeviceDescriptor(
      key = "ble:$address",
      name = name,
      manufacturer = family.manufacturer,
      connection = type,
      address = address,
      handler = family.handler,
      experimental = family.config.experimental == true,
    )
  }

  private fun familyOf(ad: Advertisement): BleFamily? {
    val name = ad.displayName().orEmpty()
    val services = ad.uuids.map { it.toString().lowercase() }
    return bleCatalog.firstOrNull { family ->
      family.namePrefix?.let { name.startsWith(it, ignoreCase = true) } == true ||
        family.models.any { it.equals(name, ignoreCase = true) } ||
        family.advertisedServices.any { it in services }
    }
  }

  private fun Advertisement.displayName(): String? =
    (name ?: peripheralName)?.trim()?.takeIf { it.isNotEmpty() }

  private fun reason(e: Throwable): String =
    when ((e as? UnmetRequirementException)?.reason) {
      UnmetRequirementReason.BluetoothDisabled -> "Bluetooth is off"
      UnmetRequirementReason.LocationServicesDisabled ->
        "Location must be on to find Bluetooth LE devices"
      else -> "Bluetooth LE is not available"
    }

  private companion object {
    const val SCAN_MS = 5_000L
    const val FIND_MS = 10_000L
  }
}
