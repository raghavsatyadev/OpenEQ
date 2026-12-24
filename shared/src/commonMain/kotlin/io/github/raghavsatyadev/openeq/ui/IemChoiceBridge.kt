package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.openeq.OpenEqServices
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

enum class IemPickerReason {
  Change,
  DeviceLinked,
  BeforeAutoEq,
}

data class IemPickerRequest(
  val reason: IemPickerReason,
  val deviceName: String? = null,
)

/** Asks which IEM is plugged in and remembers the answer per DAC. */
internal class IemChoiceBridge(
  private val services: OpenEqServices,
  private val state: MutableStateFlow<StudioUiState>,
  private val onSolveAutoEq: () -> Unit,
) {
  /** DACs already asked about in this run, so one that restarts on save does not ask again. */
  private val askedDevices = mutableSetOf<String>()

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

  fun onDeviceUnlinked() =
    state.update { if (it.iemPicker?.reason == IemPickerReason.DeviceLinked) it.copy(iemPicker = null) else it }

  fun open(reason: IemPickerReason) =
    state.update { it.copy(iemPicker = IemPickerRequest(reason, it.connectedSession?.device?.name)) }

  fun dismiss() = state.update { it.copy(iemPicker = null) }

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
