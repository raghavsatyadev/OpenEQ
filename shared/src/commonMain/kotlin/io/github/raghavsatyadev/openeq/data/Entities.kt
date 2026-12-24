package io.github.raghavsatyadev.openeq.data

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(tableName = "eq_profile", indices = [Index("updatedAt")])
data class EqProfileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val preampDb: Double,
  /** `List<EqBand>` as JSON. */
  val bandsJson: String,
  val iemName: String? = null,
  val targetName: String? = null,
  val source: String,
  val favorite: Boolean = false,
  val createdAt: Long,
  val updatedAt: Long,
)

@Entity(tableName = "fr_curve", indices = [Index("isTarget", "name")])
data class FrCurveEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val brand: String,
  val category: String,
  val isTarget: Boolean,
  /** `freq,db;freq,db;...`; [left] and [right] only when the file had both channels. */
  val points: String,
  val left: String? = null,
  val right: String? = null,
  val source: String,
  val createdAt: Long,
)

@Entity(tableName = "device_history", indices = [Index("lastConnectedAt")])
data class DeviceHistoryEntity(
  @PrimaryKey val deviceKey: String,
  val name: String,
  val manufacturer: String,
  val connectionType: String,
  val vendorId: Int? = null,
  val productId: Int? = null,
  /** Bluetooth address, COM port or IP; null for USB HID. */
  val address: String? = null,
  val handlerId: String,
  val lastSlot: Int? = null,
  val lastConnectedAt: Long,
  /** The model the user picked when the link itself does not tell models apart. */
  val modelOverride: String? = null,
)

/** Encrypted AI tuner settings (singleton row id = 1); API keys never touch plain prefs. */
@Entity(tableName = "ai_settings")
data class AiSettingsEntity(
  @PrimaryKey val id: Int = 1,
  val backendMode: String = "AUTO",
  val remoteProvider: String = "GEMINI",
  val baseUrl: String = "",
  val modelName: String = "",
  val apiKey: String = "",
  val updatedAt: Long = 0L,
) {
  override fun toString(): String =
    "AiSettingsEntity(id=$id, backendMode=$backendMode, remoteProvider=$remoteProvider, baseUrl=$baseUrl, modelName=$modelName, apiKey=${if (apiKey.isBlank()) "<empty>" else "<redacted>"})"
}
