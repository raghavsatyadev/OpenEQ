package io.github.raghavsatyadev.openeq.data

import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.EqProfile
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.FrPoint
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

enum class ProfileSource {
  Manual,
  AutoEq,
  EasyEq,
  Import,
  Device,
  ShareLink,
  Taste,
}

data class SavedProfile(
  val id: Long,
  val profile: EqProfile,
  val iemName: String?,
  val targetName: String?,
  val source: ProfileSource,
  val favorite: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
)

/** [id] is null for the curves that ship with the app. */
data class LibraryCurve(
  val id: Long?,
  val curve: FrCurve,
)

private val json = Json { ignoreUnknownKeys = true }
private val bandList = ListSerializer(EqBand.serializer())

internal fun encodeBands(bands: List<EqBand>): String = json.encodeToString(bandList, bands)

internal fun EqProfileEntity.toModel(): SavedProfile =
  SavedProfile(
    id = id,
    profile =
      EqProfile(
        name = name,
        preamp = preampDb,
        bands = runCatching { json.decodeFromString(bandList, bandsJson) }.getOrDefault(emptyList()),
      ),
    iemName = iemName,
    targetName = targetName,
    source = ProfileSource.entries.firstOrNull { it.name == source } ?: ProfileSource.Manual,
    favorite = favorite,
    createdAt = createdAt,
    updatedAt = updatedAt,
  )

internal fun FrCurve.toEntity(
  source: String,
  now: Long,
): FrCurveEntity =
  FrCurveEntity(
    name = name,
    brand = brand,
    category = category,
    isTarget = isTarget,
    points = encodePoints(points),
    left = left?.let(::encodePoints),
    right = right?.let(::encodePoints),
    source = source,
    createdAt = now,
  )

internal fun FrCurveEntity.toModel(): LibraryCurve =
  LibraryCurve(
    id,
    FrCurve(
      name = name,
      brand = brand,
      category = category,
      isTarget = isTarget,
      points = decodePoints(points),
      left = left?.let(::decodePoints),
      right = right?.let(::decodePoints),
    ),
  )

private fun encodePoints(points: List<FrPoint>): String =
  points.joinToString(";") { "${it.freq},${it.db}" }

private fun decodePoints(text: String): List<FrPoint> =
  text.split(';').mapNotNull { pair ->
    val freq = pair.substringBefore(',').toDoubleOrNull()
    val db = pair.substringAfter(',', "").toDoubleOrNull()
    if (freq == null || db == null) null else FrPoint(freq, db)
  }
