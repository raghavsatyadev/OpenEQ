package io.github.raghavsatyadev.openeq.device.transport

import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import io.github.raghavsatyadev.openeq.device.catalog.networkCatalog
import io.ktor.client.HttpClient

/**
 * Streamers on the home network. They do not announce themselves, so the user types the IP
 * address and picks the model; [describe] turns that into a device.
 */
class NetworkTransport(
  private val client: HttpClient,
  private val problem: () -> TransportStatus? = { null },
) : DeviceTransport {
  override val type = ConnectionType.NETWORK

  override suspend fun status(): TransportStatus = problem() ?: TransportStatus.Ready

  override suspend fun scan(): List<DeviceDescriptor> = emptyList()

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink {
    if (!isHomeAddress(device.address)) throw DeviceLinkException(ADDRESS_HELP)
    return HttpLink(device.address, client)
  }

  override fun close() = client.close()

  companion object {
    const val ADDRESS_HELP = "Enter the device's address on your home network, like 192.168.1.20"

    /** The device at [address], or null when that is not a home network address. */
    fun describe(
      address: String,
      modelName: String,
    ): DeviceDescriptor? {
      val ip = address.trim()
      val model = networkCatalog.firstOrNull { it.name == modelName } ?: return null
      if (!isHomeAddress(ip)) return null
      return DeviceDescriptor(
        key = "net:${model.name}:$ip",
        name = model.name,
        manufacturer = model.manufacturer,
        connection = ConnectionType.NETWORK,
        address = ip,
        handler = model.handler,
      )
    }

    /**
     * Private and link-local IPv4 only: the client accepts these devices' self-signed
     * certificates, which must never happen for an address on the internet.
     */
    fun isHomeAddress(address: String): Boolean {
      val parts = address.split('.')
      if (parts.size != 4) return false
      if (parts.any { it.length !in 1..3 || !it.all { c -> c in '0'..'9' } }) return false
      if (parts.any { it.length > 1 && it[0] == '0' }) return false
      val (a, b) = parts.map { it.toInt() }.also { if (it.any { n -> n > 255 }) return false }
      return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168) || (a == 169 && b == 254)
    }
  }
}
