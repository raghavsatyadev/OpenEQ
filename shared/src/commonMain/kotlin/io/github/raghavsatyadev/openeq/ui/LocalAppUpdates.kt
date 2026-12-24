package io.github.raghavsatyadev.openeq.ui

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates

/** The GitHub Releases updater on Android Dev/Git builds; a no-op on Prod (Play) and Desktop. */
val LocalAppUpdates = staticCompositionLocalOf<AppUpdates> { NoOpAppUpdates(currentVersion = "") }
