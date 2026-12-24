package io.github.raghavsatyadev.openeq.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.openeq.data.DeviceHistoryEntity
import io.github.raghavsatyadev.openeq.device.ConnectedDeviceSession
import io.github.raghavsatyadev.openeq.device.ConnectionType
import io.github.raghavsatyadev.openeq.device.DeviceDescriptor
import io.github.raghavsatyadev.openeq.device.DeviceScan
import io.github.raghavsatyadev.openeq.device.ExtraChange
import io.github.raghavsatyadev.openeq.device.HardwareLinkState
import io.github.raghavsatyadev.openeq.device.transport.TransportStatus
import io.github.raghavsatyadev.openeq.dsp.roundTo
import io.github.raghavsatyadev.openeq.ui.studio.LabeledSlider
import io.github.raghavsatyadev.openeq.dsp.FrCurve
import io.github.raghavsatyadev.openeq.ui.library.CurrentIemRow
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqAccents
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview
import io.github.raghavsatyadev.openeq.ui.theme.segmentedItemShape

/**
 * Hardware Linking & DAC Controls screen: USB HID, USB Serial, Bluetooth SPP/BLE, and Network.
 * Includes safety badges (Experimental, Write-only) and 1-tap Restore Original / Clear EQ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesScreen(
  linkState: HardwareLinkState,
  scan: DeviceScan,
  history: List<DeviceHistoryEntity>,
  pendingModelPicker: DeviceDescriptor?,
  darkTheme: Boolean,
  onScanUsb: () -> Unit,
  onScanBle: () -> Unit,
  onRequestBtPermissions: () -> Unit,
  onRequestLocalNetworkPermission: () -> Unit = {},
  onConnectDevice: (DeviceDescriptor) -> Unit,
  onPickModel: (DeviceDescriptor, String) -> Unit,
  onDismissModelPicker: () -> Unit,
  onConnectNetwork: (address: String, model: String) -> Unit,
  onDisconnect: () -> Unit,
  onPull: () -> Unit,
  onPush: () -> Unit,
  onRestoreOriginal: () -> Unit,
  onResetFlat: () -> Unit,
  onSelectSlot: (Int) -> Unit,
  onUpdateExtra: (ExtraChange) -> Unit,
  modifier: Modifier = Modifier,
  confirmedIem: FrCurve? = null,
  onChangeIem: () -> Unit = {},
) {
  val scheme = MaterialTheme.colorScheme
  var networkIp by remember { mutableStateOf("") }
  var networkModel by remember { mutableStateOf("WiiM") }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    // 1. Connected Device Hero Card
    val session =
      when (linkState) {
        is HardwareLinkState.Connected -> linkState.session
        is HardwareLinkState.Busy -> linkState.session
        else -> null
      }
    if (session != null) {
      ConnectedDeviceCard(
        session = session,
        busyAction = (linkState as? HardwareLinkState.Busy)?.action,
        darkTheme = darkTheme,
        onPull = onPull,
        onPush = onPush,
        onRestoreOriginal = onRestoreOriginal,
        onResetFlat = onResetFlat,
        onSelectSlot = onSelectSlot,
        onDisconnect = onDisconnect,
        confirmedIem = confirmedIem,
        onChangeIem = onChangeIem,
      )
      if (session.extrasSupport.any) {
        HardwareControlsCard(session = session, onUpdateExtra = onUpdateExtra)
      }
    } else if (linkState is HardwareLinkState.Failed) {
      Surface(shape = RoundedCornerShape(20.dp), color = scheme.errorContainer) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(OpenEqIcons.Warning, contentDescription = null, tint = scheme.onErrorContainer)
          Text(linkState.message, style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer)
        }
      }
    }

    // 2. Scan & Available Devices
    Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("USB & Bluetooth Devices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Plug in a USB-C DAC or DSP IEM cable to link", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
          }
          FilledTonalButton(onClick = onScanUsb) {
            Icon(OpenEqIcons.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Scan", maxLines = 1, softWrap = false)
          }
        }

        val btNeedsPerm =
          scan.statuses[ConnectionType.BLUETOOTH_BLE] is TransportStatus.PermissionNeeded ||
            scan.statuses[ConnectionType.BLUETOOTH_SPP] is TransportStatus.PermissionNeeded
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onScanBle) {
            Icon(OpenEqIcons.Bluetooth, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(if (ConnectionType.BLUETOOTH_BLE in scan.scanning) "Scanning BLE…" else "Scan Bluetooth LE", maxLines = 1, softWrap = false)
          }
          if (btNeedsPerm) {
            FilledTonalButton(onClick = onRequestBtPermissions) { Text("Grant Bluetooth Permission") }
          }
        }

        if (scan.devices.isEmpty()) {
          Text(
            text = "No supported USB or Bluetooth DACs detected yet. Connect your cable/dongle and tap Scan.",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            scan.devices.forEachIndexed { idx, device ->
              Surface(
                shape = segmentedItemShape(idx, scan.devices.size),
                color = scheme.surfaceContainerHigh,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                      Icon(OpenEqIcons.Usb, contentDescription = null, tint = scheme.primary)
                      Text(device.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    val flags = buildList {
                      add(device.connection.label)
                      if (device.manufacturer.isNotBlank()) add(device.manufacturer)
                      if (device.experimental) add("Experimental")
                    }.joinToString(" · ")
                    Text(flags, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                  }
                  Button(onClick = { onConnectDevice(device) }) { Text("Link", maxLines = 1, softWrap = false) }
                }
              }
            }
          }
        }
      }
    }

    // 3. Network Streamers (WiiM / Luxsin X9)
    Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(OpenEqIcons.Lan, contentDescription = null, tint = scheme.secondary)
          Text("Network Streamer (LAN)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("WiiM", "Luxsin X9").forEach { model ->
            FilterChip(selected = networkModel == model, onClick = { networkModel = model }, label = { Text(model) })
          }
        }
        OutlinedTextField(
          value = networkIp,
          onValueChange = { networkIp = it },
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Device IP address") },
          placeholder = { Text("192.168.1.50") },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
        )
        val lanNeedsPerm = scan.statuses[ConnectionType.NETWORK] is TransportStatus.PermissionNeeded
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = { onConnectNetwork(networkIp.trim(), networkModel) },
            enabled = networkIp.isNotBlank(),
          ) { Text("Connect $networkModel", maxLines = 1, softWrap = false) }
          if (lanNeedsPerm) {
            OutlinedButton(onClick = onRequestLocalNetworkPermission) { Text("Grant Local Network", maxLines = 1, softWrap = false) }
          }
        }
      }
    }

    // 4. Recent Devices
    if (history.isNotEmpty()) {
      Text("Recent Hardware", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        history.take(6).forEachIndexed { idx, h ->
          Surface(shape = segmentedItemShape(idx, history.take(6).size), color = scheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(OpenEqIcons.History, contentDescription = null, tint = scheme.onSurfaceVariant)
              Column(Modifier.weight(1f)) {
                Text(h.name, style = MaterialTheme.typography.titleSmall)
                Text("${h.manufacturer} · ${h.connectionType}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
    }
  }

  // Model picker dialog for ambiguous Bluetooth SPP ports
  if (pendingModelPicker != null) {
    AlertDialog(
      onDismissRequest = onDismissModelPicker,
      title = { Text("Choose device model") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Select the exact model for ${pendingModelPicker.name}:", style = MaterialTheme.typography.bodySmall)
          pendingModelPicker.candidates.forEach { candidate ->
            FilledTonalButton(
              onClick = { onPickModel(pendingModelPicker, candidate) },
              modifier = Modifier.fillMaxWidth(),
            ) { Text(candidate) }
          }
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = onDismissModelPicker) { Text("Cancel") } },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConnectedDeviceCard(
  session: ConnectedDeviceSession,
  busyAction: String?,
  darkTheme: Boolean,
  onPull: () -> Unit,
  onPush: () -> Unit,
  onRestoreOriginal: () -> Unit,
  onResetFlat: () -> Unit,
  onSelectSlot: (Int) -> Unit,
  onDisconnect: () -> Unit,
  confirmedIem: FrCurve?,
  onChangeIem: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  Surface(shape = RoundedCornerShape(28.dp), color = OpenEqAccents.linkedContainer(darkTheme)) {
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            text = session.device.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = OpenEqAccents.linkedColor(darkTheme),
          )
          val meta = buildList {
            add(session.handler.label)
            add("${session.constraints.maxFilters} bands")
            if (session.experimental) add("Experimental")
            if (session.constraints.writeOnly || !session.constraints.supportsRead) add("Write-only")
            if (!session.sendsPreamp) add("No hardware preamp")
            if (session.disconnectsOnSave) add("Restarts on save")
            if (busyAction != null) add("$busyAction…")
          }.joinToString(" · ")
          Text(meta, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
        }
        OutlinedButton(onClick = onDisconnect) {
          Icon(OpenEqIcons.LinkOff, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Unlink", maxLines = 1, softWrap = false)
        }
      }

      CurrentIemRow(confirmedIem, onChangeIem)

      if (session.slots.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          session.slots.forEach { slot ->
            FilterChip(
              selected = session.activeSlot == slot.id,
              onClick = { onSelectSlot(slot.id) },
              label = { Text(slot.name) },
            )
          }
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onPush, enabled = busyAction == null) {
          Icon(OpenEqIcons.Upload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Text("Push EQ", maxLines = 1, softWrap = false)
        }
        if (session.constraints.supportsRead) {
          FilledTonalButton(onClick = onPull, enabled = busyAction == null) {
            Icon(OpenEqIcons.Download, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Pull", maxLines = 1, softWrap = false)
          }
        }
        if (session.initialBands != null) {
          OutlinedButton(onClick = onRestoreOriginal, enabled = busyAction == null) {
            Icon(OpenEqIcons.Restore, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text("Restore Backup", maxLines = 1, softWrap = false)
          }
        }
        OutlinedButton(onClick = onResetFlat, enabled = busyAction == null) { Text("Clear EQ", maxLines = 1, softWrap = false) }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HardwareControlsCard(
  session: ConnectedDeviceSession,
  onUpdateExtra: (ExtraChange) -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val support = session.extrasSupport
  val state = session.extras
  Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerLow) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("DAC Hardware Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      if (state.batteryPct != null) {
        Text("Battery: ${state.batteryPct}%", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
      }
      if (support.eqEnabled) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Hardware EQ Enabled", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.eqEnabled ?: true, onCheckedChange = { onUpdateExtra(ExtraChange.EqEnabled(it)) })
        }
      }
      if (support.gainMode) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("High Gain Mode", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.gainMode ?: false, onCheckedChange = { onUpdateExtra(ExtraChange.GainMode(it)) })
        }
      }
      if (support.denoise) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Microphone Denoise", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = state.denoise ?: false, onCheckedChange = { onUpdateExtra(ExtraChange.Denoise(it)) })
        }
      }
      if (support.dacFilters.isNotEmpty()) {
        Text("DAC Reconstruction Filter", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          support.dacFilters.forEachIndexed { idx, name ->
            FilterChip(selected = state.dacFilter == idx, onClick = { onUpdateExtra(ExtraChange.DacFilter(idx)) }, label = { Text(name) })
          }
        }
      }
      if (support.dacModes.isNotEmpty()) {
        Text("Amp / DAC Mode", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          support.dacModes.forEach { m ->
            FilterChip(selected = state.dacMode == m.id, onClick = { onUpdateExtra(ExtraChange.DacMode(m.id)) }, label = { Text(m.name) })
          }
        }
      }
      if (support.balance) {
        LabeledSlider(
          label = "Channel Balance",
          valueText = "${state.balance ?: 0}",
          value = (state.balance ?: 0).toFloat(),
          range = -20f..20f,
          onChange = { onUpdateExtra(ExtraChange.Balance(it.toInt())) },
        )
      }
      if (support.micGain) {
        val r = support.micGainRange
        LabeledSlider(
          label = "Mic Gain",
          valueText = "${roundTo(state.micGain ?: 0.0, 1)} dB",
          value = (state.micGain ?: 0.0).toFloat(),
          range = r.start.toFloat()..r.endInclusive.toFloat(),
          onChange = { onUpdateExtra(ExtraChange.MicGain(roundTo(it.toDouble(), 1))) },
        )
      }
    }
  }
}

@Preview(name = "Devices Light", widthDp = 412, heightDp = 840)
@Composable
private fun DevicesScreenPreview() =
  OpenEqPreview(dark = false) {
    DevicesScreen(
      linkState = HardwareLinkState.Disconnected,
      scan =
        DeviceScan(
          devices =
            listOf(
              DeviceDescriptor("usb:1", "CrinEar Protocol Max", "CrinEar", ConnectionType.USB_HID, address = "hid://1")
            )
        ),
      history = emptyList(),
      pendingModelPicker = null,
      darkTheme = false,
      onScanUsb = {},
      onScanBle = {},
      onRequestBtPermissions = {},
      onConnectDevice = {},
      onPickModel = { _, _ -> },
      onDismissModelPicker = {},
      onConnectNetwork = { _, _ -> },
      onDisconnect = {},
      onPull = {},
      onPush = {},
      onRestoreOriginal = {},
      onResetFlat = {},
      onSelectSlot = {},
      onUpdateExtra = {},
    )
  }
