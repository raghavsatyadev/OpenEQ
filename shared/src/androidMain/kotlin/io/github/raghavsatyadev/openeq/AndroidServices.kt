package io.github.raghavsatyadev.openeq

import android.content.Context
import android.os.Build
import io.github.raghavsatyadev.openeq.audio.androidAudioDemoEngine
import io.github.raghavsatyadev.openeq.data.OpenEqRepository
import io.github.raghavsatyadev.openeq.data.androidDatabase
import io.github.raghavsatyadev.openeq.data.androidPrefs
import io.github.raghavsatyadev.openeq.device.transport.AndroidBleHost
import io.github.raghavsatyadev.openeq.device.transport.AndroidHidTransport
import io.github.raghavsatyadev.openeq.device.transport.AndroidSerialTransport
import io.github.raghavsatyadev.openeq.device.transport.AndroidSppTransport
import io.github.raghavsatyadev.openeq.device.transport.BleTransport
import io.github.raghavsatyadev.openeq.device.transport.NetworkTransport
import io.github.raghavsatyadev.openeq.device.transport.TransportStatus
import io.github.raghavsatyadev.openeq.device.transport.lanHttpClient
import io.github.raghavsatyadev.openeq.device.transport.missing

/** Make one per process, in the application class. */
fun androidServices(context: Context): OpenEqServices {
  val app = context.applicationContext
  return OpenEqServices(
    prefs = androidPrefs(app),
    repository = OpenEqRepository { androidDatabase(app) },
    audio = androidAudioDemoEngine(app),
    transports =
      listOf(
        AndroidHidTransport(app),
        AndroidSerialTransport(app),
        AndroidSppTransport(app),
        BleTransport(AndroidBleHost(app)),
        NetworkTransport(lanHttpClient()) { app.localNetworkProblem() },
      ),
  )
}

/** Android 17 asks before an app may talk to other devices on the Wi-Fi. */
private fun Context.localNetworkProblem(): TransportStatus? {
  if (Build.VERSION.SDK_INT < LOCAL_NETWORK_PERMISSION_SDK) return null
  return missing(listOf(LOCAL_NETWORK_PERMISSION))
    .takeIf { it.isNotEmpty() }
    ?.let(TransportStatus::PermissionNeeded)
}

private const val LOCAL_NETWORK_PERMISSION_SDK = 37
private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
