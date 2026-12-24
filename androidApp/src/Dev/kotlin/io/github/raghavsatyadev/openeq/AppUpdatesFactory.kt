package io.github.raghavsatyadev.openeq

import android.content.Context
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.GitHubReleasesClient
import io.github.raghavsatyadev.appkit.updater.android.AndroidGitHubUpdater

/** Sideloaded build: checks GitHub Releases, downloads the APK and opens the installer. */
fun createAppUpdates(context: Context): AppUpdates =
  AndroidGitHubUpdater(
    context = context,
    client =
      GitHubReleasesClient(
        owner = "raghavsatyadev",
        repo = "OpenEQ",
        userAgent = "OpenEQ/${BuildConfig.VERSION_NAME}",
      ),
    currentVersion = BuildConfig.VERSION_NAME,
  )
