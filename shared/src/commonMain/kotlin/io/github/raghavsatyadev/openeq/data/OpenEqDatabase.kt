package io.github.raghavsatyadev.openeq.data

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

/** Always opened through AppKit's EncryptedDatabaseDriver; there is no plain variant. */
@Database(
  entities = [EqProfileEntity::class, FrCurveEntity::class, DeviceHistoryEntity::class, AiSettingsEntity::class],
  version = 1,
)
@ConstructedBy(OpenEqDatabaseConstructor::class)
abstract class OpenEqDatabase : RoomDatabase() {
  abstract fun profiles(): EqProfileDao

  abstract fun curves(): FrCurveDao

  abstract fun devices(): DeviceHistoryDao

  abstract fun aiSettings(): AiSettingsDao

  companion object {
    /** Never rename once released. */
    const val FILE_NAME = "openeq-encrypted.db"
  }
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object OpenEqDatabaseConstructor : RoomDatabaseConstructor<OpenEqDatabase> {
  override fun initialize(): OpenEqDatabase
}
