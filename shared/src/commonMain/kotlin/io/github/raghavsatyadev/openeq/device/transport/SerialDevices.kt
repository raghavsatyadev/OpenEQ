package io.github.raghavsatyadev.openeq.device.transport

import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.NOTHING_SERVICE
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.catalog.SPP_SERVICE
import io.github.raghavsatyadev.openeq.device.catalog.SerialModel
import io.github.raghavsatyadev.openeq.device.catalog.serialCatalog

internal const val USB_BAUD = 115_200
internal const val BLUETOOTH_BAUD = 9_600

/** The USB serial device with these ids, or null when OpenEQ does not know it. */
internal fun describeUsbSerial(
  vendorId: Int,
  productId: Int,
  address: String,
): DeviceDescriptor? {
  val model =
    serialCatalog.firstOrNull { it.vendorId == vendorId && it.productId == productId } ?: return null
  return DeviceDescriptor(
    key = "serial:${vendorId.toString(16)}:${productId.toString(16)}",
    name = model.name,
    manufacturer = model.manufacturer,
    connection = ConnectionType.USB_SERIAL,
    vendorId = vendorId,
    productId = productId,
    address = address,
    handler = model.handler,
    experimental = model.config.experimental == true,
  )
}

/**
 * A Bluetooth serial device. Its name usually gives the model away; if not, the user picks from
 * the models that use one of its [services].
 */
internal fun describeBluetoothSerial(
  name: String,
  address: String,
  services: Set<String>,
): DeviceDescriptor {
  val lower = name.lowercase()
  val model = serialCatalog.firstOrNull { it.bluetoothName?.let { part -> part in lower } == true }
  val candidates =
    serialCatalog
      .filter { it.isBluetooth && (services.isEmpty() || it.serviceUuid in services) }
      .map { it.name }
  return DeviceDescriptor(
    key = "spp:$address",
    name = name,
    manufacturer = model?.manufacturer.orEmpty(),
    connection = ConnectionType.BLUETOOTH_SPP,
    address = address,
    handler = model?.handler,
    candidates = if (model == null) candidates else listOf(model.name),
    experimental = model?.config?.experimental == true,
  )
}

/** Services that mark a paired Bluetooth device as worth showing. */
internal val serialServices = setOf(SPP_SERVICE, NOTHING_SERVICE)

/** The RFCOMM service [model] listens on. */
internal fun serviceOf(model: ResolvedModel): String =
  serialCatalog.firstOrNull { it.isBluetooth && it.handler == model.handler }?.serviceUuid
    ?: SPP_SERVICE
