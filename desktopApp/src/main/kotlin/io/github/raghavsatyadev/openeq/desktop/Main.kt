package io.github.raghavsatyadev.openeq.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import javax.imageio.ImageIO
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import io.github.raghavsatyadev.appkit.desktop.tray.enableWindowsDarkAppMode
import io.github.raghavsatyadev.appkit.desktop.window.AppWindowFrame
import io.github.raghavsatyadev.appkit.desktop.window.SingleInstance
import io.github.raghavsatyadev.appkit.diagnostics.DesktopDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.openeq.audio.WavClip
import io.github.raghavsatyadev.openeq.desktopServices
import io.github.raghavsatyadev.openeq.ui.OpenEqApp
import io.github.raghavsatyadev.openeq.ui.PlatformHooks
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqTheme
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.writeString
import java.awt.Dimension
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** `-Dopeneq.variant=dev` runs beside the installed app with its own name, data and settings. */
fun main() {
  enableWindowsDarkAppMode()
  val dev = System.getProperty("openeq.variant") != "prod"
  val name = if (dev) "OpenEQ [D]" else "OpenEQ"
  val dataDir = File(System.getProperty("user.home"), if (dev) ".openeq-dev" else ".openeq")
  val shows = MutableStateFlow(0)
  if (!SingleInstance(File(dataDir, "instance")).acquire(onShow = { shows.value++ })) exitProcess(0)
  val version = appVersion()
  DiagnosticsManager.initialize(
    DiagnosticsConfig("OpenEQ", version, "raghavsatyadev/OpenEQ"),
    DesktopDiagnosticsPlatform(name),
  )
  val services = desktopServices(dataDir, dev)
  services.start()

  val hooks =
    PlatformHooks(
      isDesktop = true,
      reduceMotion = isDesktopReduceMotion(),
      copyToClipboard = { text ->
        runCatching {
          Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
      },
      pickTextFile = {
        val file = FileKit.openFilePicker(type = FileKitType.File(listOf("txt", "json", "csv")))
        file?.let { withContext(Dispatchers.IO) { it.name to it.readString() } }
      },
      pickWavFile = {
        val file = FileKit.openFilePicker(type = FileKitType.File(listOf("wav")))
        file?.let {
          withContext(Dispatchers.IO) {
            if (it.size() > WavClip.MAX_BYTES) error("Pick a WAV file under 100 MB")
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

  application(exitProcessOnExit = false) {
    val theme by services.prefs.theme.collectAsState()
    val show by shows.collectAsState()
    val windowIcon = remember { appIcon() }
    Window(
      onCloseRequest = ::exitApplication,
      title = name,
      icon = windowIcon,
      state = rememberWindowState(width = 1280.dp, height = 840.dp),
    ) {
      LaunchedEffect(Unit) { window.minimumSize = Dimension(900, 620) }
      LaunchedEffect(show) {
        window.isMinimized = false
        window.toFront()
        window.requestFocus()
      }
      OpenEqTheme(mode = theme) {
        AppWindowFrame(title = name, icon = windowIcon, dark = theme.isDark) {
          OpenEqApp(services = services, hooks = hooks, wrapTheme = false)
        }
      }
    }
  }
  runBlocking { withTimeoutOrNull(EXIT_WAIT_MS) { services.shutdown() } }
  exitProcess(0)
}

private fun appVersion(): String =
  Thread.currentThread().contextClassLoader.getResourceAsStream("openeq-version.txt")?.bufferedReader()?.use {
    it.readText().trim()
  }?.takeIf { it.isNotEmpty() }
    ?: error("Missing openeq-version.txt build resource")

private fun appIcon(): Painter? =
  Thread.currentThread().contextClassLoader.getResourceAsStream("app_icon.png")?.use { stream ->
    ImageIO.read(stream)?.toComposeImageBitmap()?.let(::BitmapPainter)
  }

private const val EXIT_WAIT_MS = 10_000L
private const val SPI_GETCLIENTAREAANIMATION = 0x1042

private fun isDesktopReduceMotion(): Boolean {
  if (!Platform.isWindows()) return false
  return runCatching {
      val on = IntByReference(1)
      WindowsAnimationApi.INSTANCE.SystemParametersInfo(SPI_GETCLIENTAREAANIMATION, 0, on, 0) && on.value == 0
    }
    .getOrDefault(false)
}

@Suppress("FunctionName")
private interface WindowsAnimationApi : StdCallLibrary {
  fun SystemParametersInfo(action: Int, param: Int, value: IntByReference, flags: Int): Boolean

  companion object {
    val INSTANCE: WindowsAnimationApi =
      Native.load("user32", WindowsAnimationApi::class.java, W32APIOptions.DEFAULT_OPTIONS)
  }
}
