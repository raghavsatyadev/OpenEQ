package io.github.raghavsatyadev.openeq.data

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.russhwolf.settings.SharedPreferencesSettings
import io.github.raghavsatyadev.appkit.database.EncryptedDatabaseDriver
import kotlinx.coroutines.Dispatchers

/** Key in the Android Keystore. Never change the names: saved data opens only with them. */
fun androidDatabase(context: Context): OpenEqDatabase {
  val app = context.applicationContext
  return Room.databaseBuilder<OpenEqDatabase>(
      context = app,
      name = app.getDatabasePath(OpenEqDatabase.FILE_NAME).absolutePath,
    )
    .setDriver(EncryptedDatabaseDriver(app, plainFile = null))
    .setQueryCoroutineContext(Dispatchers.IO)
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .build()
}

fun androidPrefs(context: Context): OpenEqPrefs =
  OpenEqPrefs(
    SharedPreferencesSettings(context.getSharedPreferences("openeq_prefs", Context.MODE_PRIVATE))
  )
