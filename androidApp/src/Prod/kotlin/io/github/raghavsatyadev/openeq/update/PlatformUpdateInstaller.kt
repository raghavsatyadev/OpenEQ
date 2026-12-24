package io.github.raghavsatyadev.openeq.update

import android.content.Context
import java.io.File

/** Prod flavor: Google Play updates the app, so the installer library is never linked. */
object PlatformUpdateInstaller {
  const val SUPPORTED: Boolean = false

  @Suppress("RedundantSuspendModifier", "UNUSED_PARAMETER")
  suspend fun install(
    context: Context,
    apkFile: File,
  ): String? = "Updates for this build come from Google Play"
}
