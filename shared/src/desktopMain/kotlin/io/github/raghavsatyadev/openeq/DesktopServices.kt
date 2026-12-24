package io.github.raghavsatyadev.openeq

import io.github.raghavsatyadev.openeq.audio.desktopAudioDemoEngine
import io.github.raghavsatyadev.openeq.data.OpenEqRepository
import io.github.raghavsatyadev.openeq.data.desktopDatabase
import io.github.raghavsatyadev.openeq.data.desktopPrefs
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.transport.BleHost
import io.github.raghavsatyadev.openeq.device.transport.BleTransport
import io.github.raghavsatyadev.openeq.device.transport.DesktopHidTransport
import io.github.raghavsatyadev.openeq.device.transport.DesktopSerialTransport
import io.github.raghavsatyadev.openeq.device.transport.NetworkTransport
import io.github.raghavsatyadev.openeq.device.transport.TransportStatus
import io.github.raghavsatyadev.openeq.device.transport.lanHttpClient
import java.io.File

/** Make one per process, after the single-instance check. [dev] keeps its own data and settings. */
fun desktopServices(
  dataDir: File,
  dev: Boolean,
): OpenEqServices =
  OpenEqServices(
    prefs = desktopPrefs(dev),
    repository = OpenEqRepository { desktopDatabase(dataDir, dev) },
    audio = desktopAudioDemoEngine(),
    transports =
      listOf(
        DesktopHidTransport(),
        DesktopSerialTransport(ConnectionType.USB_SERIAL),
        DesktopSerialTransport(ConnectionType.BLUETOOTH_SPP),
        // The desktop says that Bluetooth is off only when a scan fails.
        BleTransport(
          object : BleHost {
            override fun problem(): TransportStatus? = null
          }
        ),
        NetworkTransport(lanHttpClient()),
      ),
  )
