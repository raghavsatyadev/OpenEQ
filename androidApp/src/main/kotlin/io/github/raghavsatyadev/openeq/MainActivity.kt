package io.github.raghavsatyadev.openeq

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.raghavsatyadev.appkit.components.RelatedAppItem
import io.github.raghavsatyadev.openeq.audio.WavClip
import io.github.raghavsatyadev.openeq.dsp.EqFormatCodec
import io.github.raghavsatyadev.openeq.ui.LocalAppUpdates
import io.github.raghavsatyadev.openeq.ui.OpenEqApp
import io.github.raghavsatyadev.openeq.ui.PlatformHooks
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.init
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.writeString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
  // Buffered channels retain cold-start deep links & USB attach intents until Compose subscribes.
  private val deepLinks = Channel<String>(Channel.BUFFERED)
  private val usbAttachEvents = Channel<Unit>(Channel.BUFFERED)
  private val bleScanEvents = Channel<Unit>(Channel.BUFFERED)
  private val deepLinksFlow = deepLinks.receiveAsFlow()
  private val usbAttachFlow = usbAttachEvents.receiveAsFlow()
  private val bleScanFlow = bleScanEvents.receiveAsFlow()

  private val btPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      bleScanEvents.trySend(Unit)
    }

  private val localNetPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) {
      usbAttachEvents.trySend(Unit)
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    FileKit.init(this)
    if (savedInstanceState == null) {
      handleIntent(intent)
    }

    val app = application as OpenEqApplication
    val services = app.services
    // At most once a day; shows a dialog only when a newer release exists.
    app.updates.check(manual = false)
    val hooks =
      PlatformHooks(
        isDesktop = false,
        requestBluetoothPermissions = ::requestBtPermissions,
        requestLocalNetworkPermission = ::requestLocalNetworkPermission,
        openRelatedApp = ::openRelatedApp,
        copyToClipboard = ::copyText,
        pickTextFile = {
          val file = FileKit.openFilePicker(type = FileKitType.File(listOf("txt", "json", "csv")))
          file?.let { withContext(Dispatchers.IO) { it.name to it.readString() } }
        },
        pickWavFile = {
          val file = FileKit.openFilePicker(type = FileKitType.File(listOf("wav")))
          file?.let {
            withContext(Dispatchers.IO) {
              val len = it.size()
              if (len > WavClip.MAX_BYTES) error("Pick a WAV file under 100 MB")
              it.name to it.readBytes()
            }
          }
        },
        saveTextFile = { suggestedName, content ->
          val base = suggestedName.substringBeforeLast('.')
          val ext = suggestedName.substringAfterLast('.', "txt")
          val target = FileKit.openFileSaver(suggestedName = base, extension = ext)
          if (target != null) {
            withContext(Dispatchers.IO) { target.writeString(content) }
            true
          } else {
            false
          }
        },
      )

    setContent {
      CompositionLocalProvider(LocalAppUpdates provides app.updates) {
        OpenEqApp(
          services = services,
          hooks = hooks,
          deepLinks = deepLinksFlow,
          usbAttachEvents = usbAttachFlow,
          bleScanEvents = bleScanFlow,
          wrapTheme = true,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent == null) return
    // Reopening from Recents after Back repeats the first intent; that link was already handled.
    val replayed = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
    val uri = intent.dataString
    if (!replayed && uri != null && EqFormatCodec.isShareAddress(uri)) {
      deepLinks.trySend(uri)
    }
    if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
      usbAttachEvents.trySend(Unit)
    }
  }

  private fun requestBtPermissions() {
    val perms =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
      } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
      }
    btPermissionLauncher.launch(perms)
  }

  private fun requestLocalNetworkPermission() {
    if (Build.VERSION.SDK_INT >= 37) {
      localNetPermissionLauncher.launch("android.permission.ACCESS_LOCAL_NETWORK")
    }
  }

  /** Launches the installed [app], or opens its project page. Packages are listed in `<queries>`. */
  private fun openRelatedApp(app: RelatedAppItem) {
    val launch =
      app.androidPackage?.let { id ->
        packageManager.getLaunchIntentForPackage(id)
          ?: if (BuildConfig.DEBUG) packageManager.getLaunchIntentForPackage("$id.debug") else null
      }
    try {
      startActivity(launch ?: Intent(Intent.ACTION_VIEW, app.url.toUri()))
    } catch (_: ActivityNotFoundException) {}
  }

  private fun copyText(text: String) {
    val cm = getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("OpenEQ", text))
  }
}
