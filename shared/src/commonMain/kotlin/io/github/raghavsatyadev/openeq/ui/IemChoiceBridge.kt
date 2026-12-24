package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.LogLevel
import io.github.raghavsatyadev.openeq.OpenEqServices
import io.github.raghavsatyadev.openeq.data.IemEntry
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class IemPickerReason {
  Change,
  DeviceLinked,
  BeforeAutoEq,
}

data class IemPickerRequest(
  val reason: IemPickerReason,
  val deviceName: String? = null,
)

/** The database curve being downloaded, or the one that [failed]. */
data class IemDownload(
  val entry: IemEntry,
  val failed: Boolean = false,
)

/** Asks which IEM is plugged in and remembers the answer per DAC. */
internal class IemChoiceBridge(
  private val services: OpenEqServices,
  private val scope: CoroutineScope,
  private val state: MutableStateFlow<StudioUiState>,
  private val onSolveAutoEq: () -> Unit,
) {
  /** DACs already asked about in this run, so one that restarts on save does not ask again. */
  private val askedDevices = mutableSetOf<String>()
  private var downloadJob: Job? = null

  fun onDeviceLinked(session: ConnectedDeviceSession) {
    val key = session.device.key
    val remembered = services.prefs.deviceIems.value[key]
    if (remembered == null) {
      if (askedDevices.add(key)) open(IemPickerReason.DeviceLinked)
      return
    }
    if (remembered.isEmpty()) return
    services.prefs.setSelectedIem(remembered)
    state.update { cur ->
      val curve = cur.libraryCurves.firstOrNull { !it.curve.isTarget && it.curve.displayName == remembered }?.curve
      if (curve == null) cur else cur.copy(selectedIem = curve)
    }
  }

  fun onDeviceUnlinked() {
    cancelDownload()
    state.update { if (it.iemPicker?.reason == IemPickerReason.DeviceLinked) it.copy(iemPicker = null) else it }
  }

  fun open(reason: IemPickerReason) {
    state.update { it.copy(iemPicker = IemPickerRequest(reason, it.connectedSession?.device?.name)) }
    if (state.value.iemDatabase.isEmpty()) {
      scope.launch {
        val entries = services.iemDatabase.entries()
        state.update { it.copy(iemDatabase = entries) }
      }
    }
  }

  fun dismiss() {
    cancelDownload()
    state.update { it.copy(iemPicker = null) }
  }

  /** Downloads a database curve, keeps it in the library and selects it. */
  fun download(entry: IemEntry) {
    cancelDownload()
    val saved = state.value.libraryCurves.firstOrNull { !it.curve.isTarget && it.curve.displayName == entry.curveName }
    if (saved != null) return select(saved.curve)
    state.update { it.copy(iemDownload = IemDownload(entry)) }
    downloadJob =
      scope.launch {
        try {
          val curve = services.iemDatabase.download(entry)
          // Without storage the curve still works until the app closes, like an imported one.
          runCatching { services.repository.saveCurve(curve, source = "autoeq") }
          ensureActive()
          select(curve)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          DiagnosticsManager.log(LogLevel.WARN, "IemDatabase", "Curve not downloaded", e)
          state.update { it.copy(iemDownload = IemDownload(entry, failed = true)) }
        }
      }
  }

  private fun cancelDownload() {
    downloadJob?.cancel()
    downloadJob = null
    state.update { it.copy(iemDownload = null) }
  }

  /** AutoEQ needs a real answer: fitting someone else's response would not flatten this IEM. */
  fun runAutoEq() = if (state.value.confirmedIem == null) open(IemPickerReason.BeforeAutoEq) else onSolveAutoEq()

  fun select(curve: FrCurve) {
    val resumeAutoEq = state.value.iemPicker?.reason == IemPickerReason.BeforeAutoEq
    services.prefs.setSelectedIem(curve.displayName)
    state.value.connectedSession?.let { services.prefs.setDeviceIem(it.device.key, curve.displayName) }
    state.update {
      it.copy(
        selectedIem = curve,
        chosenIem = services.prefs.selectedIem.value,
        deviceIems = services.prefs.deviceIems.value,
        iemPicker = null,
        iemDownload = null,
      )
    }
    if (resumeAutoEq) onSolveAutoEq()
  }

  /** "My IEM is not listed": stop asking on every link, but keep it unknown for AutoEQ. */
  fun markNotListed() {
    val session = state.value.connectedSession
    if (session != null) services.prefs.setDeviceIem(session.device.key, "") else services.prefs.setSelectedIem(null)
    dismiss()
  }
}
