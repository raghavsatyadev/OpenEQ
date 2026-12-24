package io.github.raghavsatyadev.openeq.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EqProfileDao {
  @Query("SELECT * FROM eq_profile ORDER BY favorite DESC, updatedAt DESC")
  fun observeAll(): Flow<List<EqProfileEntity>>

  @Query("SELECT * FROM eq_profile WHERE id = :id") suspend fun byId(id: Long): EqProfileEntity?

  @Query("SELECT COUNT(*) FROM eq_profile") suspend fun count(): Int

  @Insert suspend fun insert(entity: EqProfileEntity): Long

  @Query(
    "UPDATE eq_profile SET name = :name, preampDb = :preampDb, bandsJson = :bandsJson, " +
      "iemName = :iemName, targetName = :targetName, updatedAt = :updatedAt WHERE id = :id"
  )
  suspend fun update(
    id: Long,
    name: String,
    preampDb: Double,
    bandsJson: String,
    iemName: String?,
    targetName: String?,
    updatedAt: Long,
  ): Int

  @Query("UPDATE eq_profile SET favorite = :favorite WHERE id = :id")
  suspend fun setFavorite(
    id: Long,
    favorite: Boolean,
  )

  @Query("DELETE FROM eq_profile WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface FrCurveDao {
  @Query("SELECT * FROM fr_curve ORDER BY isTarget DESC, brand, name")
  fun observeAll(): Flow<List<FrCurveEntity>>

  @Insert suspend fun insert(entity: FrCurveEntity): Long

  @Query("DELETE FROM fr_curve WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface DeviceHistoryDao {
  @Query("SELECT * FROM device_history ORDER BY lastConnectedAt DESC")
  fun observeAll(): Flow<List<DeviceHistoryEntity>>

  @Query("SELECT * FROM device_history WHERE deviceKey = :key")
  suspend fun byKey(key: String): DeviceHistoryEntity?

  @Upsert suspend fun upsert(entity: DeviceHistoryEntity)

  @Query("DELETE FROM device_history WHERE deviceKey = :key") suspend fun delete(key: String)
}

@Dao
interface AiSettingsDao {
  @Query("SELECT * FROM ai_settings WHERE id = 1")
  fun observe(): Flow<AiSettingsEntity?>

  @Query("SELECT * FROM ai_settings WHERE id = 1")
  suspend fun get(): AiSettingsEntity?

  @Upsert suspend fun upsert(entity: AiSettingsEntity)
}
