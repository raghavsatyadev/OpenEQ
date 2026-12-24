package io.github.raghavsatyadev.openeq.update

import android.content.Context
import io.github.raghavsatyadev.appkit.updater.android.installLocalApk
import java.io.File

/** Dev flavor: a PackageInstaller session through AppKit. Returns an error text, or null when done. */
object PlatformUpdateInstaller {
  const val SUPPORTED: Boolean = true

  suspend fun install(
    context: Context,
    apkFile: File,
  ): String? = installLocalApk(context, apkFile, silent = true)
}
