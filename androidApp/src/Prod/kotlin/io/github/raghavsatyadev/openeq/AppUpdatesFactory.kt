package io.github.raghavsatyadev.openeq

import android.content.Context
import io.github.raghavsatyadev.appkit.updater.AppUpdates
import io.github.raghavsatyadev.appkit.updater.NoOpAppUpdates

/** Play Store build: Google Play updates it, so it never checks or installs anything itself. */
@Suppress("UNUSED_PARAMETER")
fun createAppUpdates(context: Context): AppUpdates = NoOpAppUpdates(BuildConfig.VERSION_NAME)
