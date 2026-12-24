package io.github.raghavsatyadev.openeq

import android.app.Application
import io.github.raghavsatyadev.appkit.diagnostics.AndroidDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager

class OpenEqApplication : Application() {
  lateinit var services: OpenEqServices
    private set

  override fun onCreate() {
    super.onCreate()
    DiagnosticsManager.initialize(
      DiagnosticsConfig("OpenEQ", BuildConfig.VERSION_NAME, "raghavsatyadev/OpenEQ"),
      AndroidDiagnosticsPlatform(this),
      promptOnFirstRun = true,
    )
    services = androidServices(this)
    services.start()
  }
}
