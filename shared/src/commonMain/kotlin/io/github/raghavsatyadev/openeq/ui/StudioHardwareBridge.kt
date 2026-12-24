package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.openeq.OpenEqServices
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.DeviceResult
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Hardware-link and safety-gated push operations extracted from [StudioController] to keep files concise. */
internal class StudioHardwareBridge(
  private val services: OpenEqServices,
  private val scope: CoroutineScope,
  private val state: MutableStateFlow<StudioUiState>,
  private val onSyncAudio: () -> Unit,
  private val onResetFlat: () -> Unit,
  private val onToast: (String) -> Unit,
) {
  fun scanDevices(includeBle: Boolean = false) {
    scope.launch {
      val types =
        if (includeBle) {
          setOf(
            ConnectionType.USB_HID,
            ConnectionType.USB_SERIAL,
            ConnectionType.BLUETOOTH_SPP,
            ConnectionType.BLUETOOTH_BLE,
            ConnectionType.NETWORK,
          )
        } else {
          setOf(
            ConnectionType.USB_HID,
            ConnectionType.USB_SERIAL,
            ConnectionType.BLUETOOTH_SPP,
            ConnectionType.NETWORK,
          )
        }
      services.link.finder.scan(types)
    }
  }

  fun onDeviceTapped(device: DeviceDescriptor) {
    if (device.needsModelChoice) {
      state.update { it.copy(pendingModelPicker = device) }
    } else {
      connectDevice(device, null)
    }
  }

  fun dismissModelPicker() = state.update { it.copy(pendingModelPicker = null) }

  fun connectDevice(device: DeviceDescriptor, modelName: String?) {
    state.update { it.copy(pendingModelPicker = null) }
    scope.launch {
      when (val r = services.link.connect(device, modelName)) {
        is DeviceResult.Done -> onToast(r.warnings.firstOrNull() ?: "Linked ${device.name}")
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun connectNetworkDevice(address: String, modelName: String) {
    scope.launch {
      when (val r = services.connectNetwork(address, modelName)) {
        is DeviceResult.Done -> onToast(r.warnings.firstOrNull() ?: "Linked $modelName")
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun disconnectDevice() {
    scope.launch {
      services.link.disconnect()
      onToast("Disconnected")
    }
  }

  fun pullFromDevice() {
    scope.launch {
      when (val r = services.link.refresh()) {
        is DeviceResult.Done -> {
          val session = state.value.connectedSession
          if (session?.bands != null) {
            state.update { cur ->
              val next =
                cur.copy(
                  bands = session.bands,
                  preampDb = session.preamp ?: BiquadMath.autoPreamp(session.bands),
                  autoPreamp = session.preamp == null,
                )
              next.copy(safety = recomputeSafety(next))
            }
            onSyncAudio()
          }
          onToast(r.warnings.firstOrNull() ?: "Pulled EQ from device")
        }
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  /** Safety-gated hardware push: evaluates the actual fitted plan and snapshots what the user reviews. */
  fun requestPushToDevice(slot: Int? = null, activate: Boolean = true) {
    val cur = state.value
    val session =
      cur.connectedSession
        ?: run {
          onToast("Link a device first")
          return
        }
    val rawPreamp = if (cur.autoPreamp) BiquadMath.autoPreamp(cur.bands) else cur.preampDb
    val safety = recomputeSafety(cur)
    state.update { it.copy(safety = safety) }
    if (safety.hasHardBlock || safety.requiresConfirmation) {
      state.update {
        it.copy(
          pendingPushConfirmation =
            PendingPushConfirmation(
              targetSlot = slot,
              activate = activate,
              safety = safety,
              deviceName = session.device.name,
              deviceKey = session.device.key,
              hasBackup = session.initialBands != null,
              snapshotBands = cur.bands,
              snapshotPreamp = rawPreamp,
              syncStudioOnConfirm = false,
              doneMessage = "Saved EQ to device",
            )
        )
      }
    } else {
      executePush(cur.bands, rawPreamp, slot, activate, safety, "Saved EQ to device")
    }
  }

  fun dismissPushConfirmation() = state.update { it.copy(pendingPushConfirmation = null) }

  fun confirmDangerousPush() {
    val pending = state.value.pendingPushConfirmation ?: return
    state.update { it.copy(pendingPushConfirmation = null) }
    val session = state.value.connectedSession
    if (session == null || session.device.key != pending.deviceKey) {
      onToast("Connected device changed — cancelled push for safety")
      return
    }
    if (pending.safety.hasHardBlock) {
      onToast("Blocked unsafe or unstable filter — fix before pushing")
      return
    }
    if (pending.syncStudioOnConfirm) {
      state.update { cur ->
        val next = cur.copy(bands = pending.snapshotBands, preampDb = pending.snapshotPreamp, autoPreamp = false)
        next.copy(safety = recomputeSafety(next))
      }
      onSyncAudio()
    }
    executePush(
      bands = pending.snapshotBands,
      preamp = pending.snapshotPreamp,
      slot = pending.targetSlot,
      activate = pending.activate,
      safety = pending.safety,
      doneMessage = pending.doneMessage,
    )
  }

  private fun executePush(
    bands: List<io.github.raghavsatyadev.openeq.dsp.EqBand>,
    preamp: Double,
    slot: Int?,
    activate: Boolean,
    safety: io.github.raghavsatyadev.openeq.dsp.SafetyAssessment,
    doneMessage: String,
  ) {
    if (safety.hasHardBlock) {
      onToast("Blocked unsafe or unstable filter — fix before pushing")
      return
    }
    scope.launch {
      when (val r = services.link.push(bands, preamp, slot = slot, activate = activate)) {
        is DeviceResult.Done -> onToast(r.warnings.firstOrNull() ?: doneMessage)
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun restoreDeviceOriginal() {
    val session = state.value.connectedSession ?: run {
      onToast("Link a device first")
      return
    }
    val bands = session.initialBands ?: run {
      onToast("No pre-edit backup was read for this slot")
      return
    }
    val preamp = session.initialPreamp ?: 0.0
    if (session.experimental) {
      val safety =
        io.github.raghavsatyadev.openeq.dsp.SafetyGuard.evaluate(
          bands = bands,
          preampDb = preamp,
          autoPreampEnabled = false,
          constraints = session.constraints,
          experimentalDevice = true,
          sendsPreamp = session.sendsPreamp,
        )
      state.update {
        it.copy(
          pendingPushConfirmation =
            PendingPushConfirmation(
              targetSlot = session.activeSlot,
              activate = false,
              safety = safety,
              deviceName = session.device.name,
              deviceKey = session.device.key,
              hasBackup = true,
              snapshotBands = bands,
              snapshotPreamp = preamp,
              syncStudioOnConfirm = true,
              doneMessage = "Restored pre-edit backup",
            ),
        )
      }
      return
    }
    scope.launch {
      when (val r = services.link.restoreOriginal()) {
        is DeviceResult.Done -> {
          pullFromDevice()
          onToast(r.warnings.firstOrNull() ?: "Restored pre-edit backup")
        }
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun resetDeviceFlat() {
    val session = state.value.connectedSession ?: run {
      onToast("Link a device first")
      return
    }
    val flat = List(session.constraints.maxFilters.coerceAtLeast(1)) { io.github.raghavsatyadev.openeq.dsp.EqBand.Reset }
    if (session.experimental) {
      val safety =
        io.github.raghavsatyadev.openeq.dsp.SafetyGuard.evaluate(
          bands = flat,
          preampDb = 0.0,
          autoPreampEnabled = true,
          constraints = session.constraints,
          experimentalDevice = true,
          sendsPreamp = session.sendsPreamp,
        )
      state.update {
        it.copy(
          pendingPushConfirmation =
            PendingPushConfirmation(
              targetSlot = null,
              activate = false,
              safety = safety,
              deviceName = session.device.name,
              deviceKey = session.device.key,
              hasBackup = session.initialBands != null,
              snapshotBands = flat,
              snapshotPreamp = 0.0,
              syncStudioOnConfirm = true,
              doneMessage = "Device slot reset to flat",
            ),
        )
      }
      return
    }
    scope.launch {
      when (val r = services.link.resetFlat()) {
        is DeviceResult.Done -> {
          onResetFlat()
          onToast(r.warnings.firstOrNull() ?: "Device slot reset to flat")
        }
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun selectDeviceSlot(slot: Int) {
    scope.launch {
      when (val r = services.link.selectSlot(slot)) {
        is DeviceResult.Done -> pullFromDevice()
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }

  fun updateDeviceExtra(change: ExtraChange) {
    scope.launch {
      when (val r = services.link.update(change)) {
        is DeviceResult.Done -> if (r.warnings.isNotEmpty()) onToast(r.warnings.first())
        is DeviceResult.Failed -> onToast(r.message)
      }
    }
  }
}
