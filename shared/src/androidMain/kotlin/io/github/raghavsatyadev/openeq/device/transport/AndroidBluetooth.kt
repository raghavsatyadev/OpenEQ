package io.github.raghavsatyadev.openeq.device.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.juul.kable.PeripheralBuilder
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.catalog.ResolvedModel
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Runtime permissions still missing from [wanted]. */
internal fun Context.missing(wanted: List<String>): List<String> = wanted.filter {
  ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
}

private fun Context.bluetoothProblem(permissions: List<String>): TransportStatus? {
  val adapter = getSystemService(BluetoothManager::class.java)?.adapter
  val missing = missing(permissions)
  return when {
    adapter == null -> TransportStatus.Unavailable("This phone has no Bluetooth")
    missing.isNotEmpty() -> TransportStatus.PermissionNeeded(missing)
    !adapter.isEnabled -> TransportStatus.Unavailable("Bluetooth is off")
    else -> null
  }
}

/** Bluetooth LE needs scan and connect; before Android 12 a scan counts as location access. */
class AndroidBleHost(context: Context) : BleHost {
  private val app = context.applicationContext

  override fun problem(): TransportStatus? =
    app.bluetoothProblem(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
      } else {
        listOf(Manifest.permission.ACCESS_FINE_LOCATION)
      }
    )

  /** Android starts at 20 bytes per packet; EQ frames are longer. */
  override fun configure(builder: PeripheralBuilder) {
    builder.mtu = LONGEST_MTU
  }

  private companion object {
    const val LONGEST_MTU = 517
  }
}

/** Paired headphones that take their EQ over a Bluetooth serial (RFCOMM) channel. */
@SuppressLint("MissingPermission")
class AndroidSppTransport(context: Context) : DeviceTransport {
  private val app = context.applicationContext

  override val type = ConnectionType.BLUETOOTH_SPP

  private val permissions =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      listOf(Manifest.permission.BLUETOOTH_CONNECT)
    } else {
      emptyList()
    }

  override suspend fun status(): TransportStatus =
    app.bluetoothProblem(permissions) ?: TransportStatus.Ready

  override suspend fun scan(): List<DeviceDescriptor> =
    withContext(Dispatchers.IO) {
      paired().mapNotNull { device ->
        val services = device.uuids.orEmpty().map { it.uuid.toString() }.filter { it in serialServices }
        val name = device.name ?: device.address
        val found = describeBluetoothSerial(name, device.address, services.toSet())
        val audio = device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        // Unknown names stay visible only for audio devices that have a serial channel.
        found.takeIf { it.handler != null || (audio && services.isNotEmpty()) }
      }
    }

  override suspend fun open(
    device: DeviceDescriptor,
    model: ResolvedModel,
  ): DeviceLink {
    val target =
      withContext(Dispatchers.IO) { paired().firstOrNull { it.address == device.address } }
        ?: throw DeviceLinkException("Pair ${device.name} in Android's Bluetooth settings first")
    val socket = target.createRfcommSocketToServiceRecord(UUID.fromString(serviceOf(model)))
    connect(socket, device.name)
    return SppLink(socket).also { it.start() }
  }

  private suspend fun connect(
    socket: BluetoothSocket,
    name: String,
  ) {
    try {
      withTimeout(CONNECT_MS) {
        // Closing the socket is the only way to end a blocking connect.
        var connected = false
        val watch =
          launch(start = CoroutineStart.UNDISPATCHED) {
            try {
              awaitCancellation()
            } finally {
              if (!connected) runCatching { socket.close() }
            }
          }
        withContext(Dispatchers.IO) { socket.connect() }
        connected = true
        watch.cancel()
      }
    } catch (_: TimeoutCancellationException) {
      throw NoReplyException("$name did not accept the connection")
    } catch (e: IOException) {
      runCatching { socket.close() }
      throw DeviceLinkException("$name could not be reached. Check that it is switched on", e)
    }
  }

  private fun paired(): Collection<BluetoothDevice> =
    app.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()

  private companion object {
    const val CONNECT_MS = 15_000L
  }
}

private class SppLink(private val socket: BluetoothSocket) : DeviceLink() {
  private val reader = Thread(::readLoop, "openeq-spp").apply { isDaemon = true }

  fun start() = reader.start()

  private fun readLoop() {
    val buffer = ByteArray(READ_SIZE)
    try {
      while (true) {
        val count = socket.inputStream.read(buffer)
        if (count < 0) break
        if (count > 0) deliver(0, buffer.copyOf(count))
      }
    } catch (_: IOException) {
      // The other side hung up, or close() ran.
    }
    markClosed()
  }

  override suspend fun send(
    reportId: Int,
    data: ByteArray,
  ) = runInterruptible(Dispatchers.IO) {
    try {
      socket.outputStream.write(data)
      socket.outputStream.flush()
    } catch (e: IOException) {
      throw LinkClosedException(e)
    }
  }

  override suspend fun close() {
    markClosed()
    withContext(NonCancellable + Dispatchers.IO) { runCatching { socket.close() } }
  }

  private companion object {
    const val READ_SIZE = 1_024
  }
}
