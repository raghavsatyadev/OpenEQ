package io.github.raghavsatyadev.openeq.data

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.russhwolf.settings.PreferencesSettings
import io.github.raghavsatyadev.appkit.database.EncryptedDatabaseDriver
import io.github.raghavsatyadev.appkit.database.encryptedDatabaseAvailable
import java.io.File
import java.util.prefs.Preferences
import kotlinx.coroutines.Dispatchers

/**
 * Key in Windows DPAPI or the Linux Secret Service. Never change the app id, folder or key name:
 * saved data opens only with them. Systems without a key store get no database at all.
 */
fun desktopDatabase(
  dataDir: File,
  dev: Boolean,
): OpenEqDatabase {
  val file = File(dataDir, OpenEqDatabase.FILE_NAME)
  // An existing file always goes to the driver, so a locked keyring reports its real reason.
  if (!file.exists() && !encryptedDatabaseAvailable) {
    throw StorageUnavailableException(
      "This computer has no key store for the encrypted library, so nothing can be saved"
    )
  }
  dataDir.mkdirs()
  return Room.databaseBuilder<OpenEqDatabase>(name = file.absolutePath)
    .setDriver(
      EncryptedDatabaseDriver(
        appId = "io.github.raghavsatyadev.openeq" + if (dev) ".debug" else "",
        plainFile = null,
        keyDir = dataDir,
      )
    )
    .setQueryCoroutineContext(Dispatchers.IO)
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .build()
}

/** Each variant has its own node, so a dev build never touches the installed app's settings. */
fun desktopPrefs(dev: Boolean): OpenEqPrefs =
  OpenEqPrefs(PreferencesSettings(Preferences.userRoot().node(if (dev) "openeq-dev" else "openeq")))
