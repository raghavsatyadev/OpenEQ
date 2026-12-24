package io.github.raghavsatyadev.openeq.data

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.openeq.dsp.EqProfile
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.dsp.StarterLibrary
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Whether saved data can be read. The studio itself works without storage. */
sealed interface StorageState {
  data object Closed : StorageState

  data object Ready : StorageState

  /** No key store, or the key cannot be read now. Nothing is ever written unencrypted instead. */
  data class Unavailable(val message: String) : StorageState
}

class StorageUnavailableException(message: String) : Exception(message)

/** Saved profiles, imported curves and device history on the encrypted database. */
@OptIn(ExperimentalCoroutinesApi::class)
class OpenEqRepository(
  private val io: CoroutineDispatcher = Dispatchers.IO,
  private val openDatabase: () -> OpenEqDatabase,
) {
  private val lock = Mutex()
  private val database = MutableStateFlow<OpenEqDatabase?>(null)
  private val _storage = MutableStateFlow<StorageState>(StorageState.Closed)

  val storage: StateFlow<StorageState> = _storage.asStateFlow()

  val profiles: Flow<List<SavedProfile>> =
    observe(emptyList()) { db -> db.profiles().observeAll().map { rows -> rows.map { it.toModel() } } }

  /** Imported curves after the ones that ship with the app. */
  val curves: Flow<List<LibraryCurve>> =
    observe(emptyList()) { db -> db.curves().observeAll().map { rows -> rows.map { it.toModel() } } }
      .map { saved -> StarterLibrary.all.map { LibraryCurve(null, it) } + saved }

  val deviceHistory: Flow<List<DeviceHistoryEntity>> =
    observe(emptyList()) { db -> db.devices().observeAll() }

  val aiSettings: Flow<AiSettingsEntity?> =
    observe(null) { db -> db.aiSettings().observe() }

  suspend fun getAiSettings(): AiSettingsEntity? = write { it.aiSettings().get() }

  suspend fun saveAiSettings(entity: AiSettingsEntity) =
    write { it.aiSettings().upsert(entity.copy(id = 1, updatedAt = now())) }

  /** Opens the database; call again to retry after [StorageState.Unavailable]. */
  suspend fun open(): StorageState {
    lock.withLock {
      if (database.value == null) {
        withContext(io) {
          var opened: OpenEqDatabase? = null
          try {
            opened = openDatabase()
            // Room opens lazily: this first query is what reads the key and the file.
            opened.profiles().count()
            database.value = opened
            _storage.value = StorageState.Ready
          } catch (e: CancellationException) {
            opened?.close()
            throw e
          } catch (e: Exception) {
            opened?.close()
            DiagnosticsManager.recordNonFatal(TAG, "Database did not open", e)
            _storage.value =
              StorageState.Unavailable(e.message ?: "The encrypted library could not be opened")
          }
        }
      }
    }
    return _storage.value
  }

  suspend fun saveProfile(
    profile: EqProfile,
    source: ProfileSource,
    iemName: String? = null,
    targetName: String? = null,
  ): Long {
    val now = now()
    return write {
      it
        .profiles()
        .insert(
          EqProfileEntity(
            name = profile.name,
            preampDb = profile.preamp,
            bandsJson = encodeBands(profile.bands),
            iemName = iemName,
            targetName = targetName,
            source = source.name,
            createdAt = now,
            updatedAt = now,
          )
        )
    }
  }

  /** False when the profile was deleted in the meantime. */
  suspend fun updateProfile(
    id: Long,
    profile: EqProfile,
    iemName: String?,
    targetName: String?,
  ): Boolean = write {
    val bands = encodeBands(profile.bands)
    it.profiles().update(id, profile.name, profile.preamp, bands, iemName, targetName, now()) > 0
  }

  suspend fun profile(id: Long): SavedProfile? = write { it.profiles().byId(id)?.toModel() }

  suspend fun setFavorite(
    id: Long,
    favorite: Boolean,
  ) = write { it.profiles().setFavorite(id, favorite) }

  suspend fun deleteProfile(id: Long) = write { it.profiles().delete(id) }

  suspend fun saveCurve(
    curve: FrCurve,
    source: String = "import",
  ): Long = write { it.curves().insert(curve.toEntity(source, now())) }

  suspend fun deleteCurve(id: Long) = write { it.curves().delete(id) }

  suspend fun device(key: String): DeviceHistoryEntity? = write { it.devices().byKey(key) }

  suspend fun rememberDevice(entity: DeviceHistoryEntity) = write { it.devices().upsert(entity) }

  suspend fun forgetDevice(key: String) = write { it.devices().delete(key) }

  private suspend fun <T> write(block: suspend (OpenEqDatabase) -> T): T {
    val state = open()
    val db = database.value
    if (db == null) {
      val reason = (state as? StorageState.Unavailable)?.message ?: "The library is not open"
      throw StorageUnavailableException(reason)
    }
    return withContext(io) { block(db) }
  }

  /** Emits [empty] until the database opens, so screens never wait for it. */
  private fun <T> observe(
    empty: T,
    query: (OpenEqDatabase) -> Flow<T>,
  ): Flow<T> = flow {
    open()
    emitAll(database.flatMapLatest { db -> if (db == null) flowOf(empty) else query(db) })
  }
    .catch { e ->
      DiagnosticsManager.recordNonFatal(TAG, "Library query failed", e)
      emit(empty)
    }

  private fun now(): Long = Clock.System.now().toEpochMilliseconds()

  private companion object {
    const val TAG = "Library"
  }
}
