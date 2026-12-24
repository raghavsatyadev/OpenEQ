package io.github.raghavsatyadev.openeq

import android.app.Application
import io.github.raghavsatyadev.appkit.diagnostics.AndroidDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.updater.AppUpdates

class OpenEqApplication : Application() {
  lateinit var services: OpenEqServices
    private set

  /** One per process, so a rotation keeps a running download. */
  lateinit var updates: AppUpdates
    private set

  override fun onCreate() {
    super.onCreate()
    DiagnosticsManager.initialize(
      DiagnosticsConfig("OpenEQ", BuildConfig.VERSION_NAME, "raghavsatyadev/OpenEQ"),
      AndroidDiagnosticsPlatform(this),
      promptOnFirstRun = true,
    )
    updates = createAppUpdates(this)
    services = androidServices(this)
    services.start()
  }
}
