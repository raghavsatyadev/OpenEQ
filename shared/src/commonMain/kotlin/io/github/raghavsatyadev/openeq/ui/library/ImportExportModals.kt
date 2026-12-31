package io.github.raghavsatyadev.openeq.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.qrose.options.QrErrorCorrectionLevel
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.EqFormatCodec
import io.github.raghavsatyadev.openeq.dsp.EqProfile
import io.github.raghavsatyadev.openeq.dsp.FilterType
import io.github.raghavsatyadev.openeq.ui.components.ChoicePillGrid
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqIcons
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

private enum class ExportFormat(val label: String, val ext: String) {
  APO("EqualizerAPO", "txt"),
  WAVELET("Wavelet", "txt"),
  POWERAMP("Poweramp", "json"),
  SHARE_QR("Link + QR", "txt"),
}

/** Export modal: EqualizerAPO, Wavelet GraphicEQ, Poweramp JSON, and a share link with its QR code. */
@Composable
fun ExportProfileDialog(
  profile: EqProfile,
  canSaveFile: Boolean,
  onCopy: (String) -> Unit,
  onSaveFile: (suggestedName: String, content: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var format by remember { mutableStateOf(ExportFormat.APO) }
  val payload =
    remember(profile, format) {
      when (format) {
        ExportFormat.APO -> EqFormatCodec.toParametricText(profile)
        ExportFormat.WAVELET -> EqFormatCodec.toGraphicEqText(profile)
        ExportFormat.POWERAMP -> EqFormatCodec.toPowerampJson(profile)
        ExportFormat.SHARE_QR -> EqFormatCodec.toShareLink(profile)
      }
    }
  val fileSlug = profile.name.ifBlank { "openeq" }.lowercase().replace(Regex("[^a-z0-9]+"), "-")

  EnergyDialog(
    onDismissRequest = onDismiss,
    title = { Text("Export & Share EQ") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ChoicePillGrid(
          items = ExportFormat.entries,
          columns = 2,
          selected = { format == it },
          label = { it.label },
          onSelect = { format = it },
        )
        if (format == ExportFormat.SHARE_QR) {
          ShareQrCode(payload)
        }
        GlassPanel(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
          Text(
            text = payload,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(10.dp),
          )
        }
      }
    },
    confirmButton = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EnergyGhostButton(onClick = onDismiss) {
          Text("Close", maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.weight(1f))
        if (canSaveFile) {
          EnergySecondaryButton(onClick = { onSaveFile("$fileSlug.${format.ext}", payload) }) {
            Icon(OpenEqIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("Save", maxLines = 1, softWrap = false)
          }
        }
        EnergyButton(onClick = { onCopy(payload) }) {
          Icon(OpenEqIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("Copy", maxLines = 1, softWrap = false)
        }
      }
    },
  )
}

/**
 * The QR as wide as the dialog allows, because a link with 15 bands has 70 to 80 modules per side. The
 * white margin stays at least four modules wide in both themes, as scanners expect.
 */
@Composable
private fun ShareQrCode(link: String) {
  if (link.length > QR_MAX_CHARS) {
    Text(
      text = "This EQ has too many bands for a QR code. Copy the link instead.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    return
  }
  val level = if (link.length <= QR_MEDIUM_CHARS) QrErrorCorrectionLevel.Medium else QrErrorCorrectionLevel.Low
  Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Image(
      painter = rememberQrCodePainter(link, errorCorrectionLevel = level),
      contentDescription = "Share EQ QR code",
      modifier =
        Modifier
          .widthIn(max = 320.dp)
          .fillMaxWidth()
          .aspectRatio(1f)
          .background(Color.White, RoundedCornerShape(16.dp))
          .padding(24.dp),
    )
  }
}

/** Longer links drop to low error correction, which keeps the modules large enough to scan. */
private const val QR_MEDIUM_CHARS = 600

/** The largest QR code holds 2,953 bytes. */
private const val QR_MAX_CHARS = 2_900

@Preview(name = "Share QR Light", widthDp = 320)
@Composable
private fun ShareQrLightPreview() = ShareQrPreview(dark = false)

@Preview(name = "Share QR Dark", widthDp = 320)
@Composable
private fun ShareQrDarkPreview() = ShareQrPreview(dark = true)

@Composable
private fun ShareQrPreview(dark: Boolean) = OpenEqPreview(dark = dark) {
  GlassPanel(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    val bands = List(15) { EqBand(FilterType.PK, 40.0 * (it + 1) * (it + 1), 1.5 - it % 4, 1.41) }
    ShareQrCode(EqFormatCodec.toShareLink(EqProfile("Warm evening", -3.2, bands)))
  }
}

/** Import modal: paste EqualizerAPO, Wavelet GraphicEQ, Poweramp JSON, FR .txt, or an OpenEQ link, or pick a file. */
@Composable
fun ImportContentDialog(
  canPickFile: Boolean,
  onPickFile: () -> Unit,
  onImportText: (text: String, name: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var rawText by remember { mutableStateOf("") }

  EnergyDialog(
    onDismissRequest = onDismiss,
    title = { Text("Import EQ or FR Curve") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Supports EqualizerAPO / Squiglink .txt, Wavelet GraphicEQ, Poweramp JSON, AudioTools/REW FR curves, and OpenEQ share links.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (canPickFile) {
          EnergySecondaryButton(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) {
            Icon(OpenEqIcons.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Pick file from device", maxLines = 1, softWrap = false)
          }
        }
        EnergyTextField(
          value = name,
          onValueChange = { name = it },
          modifier = Modifier.fillMaxWidth(),
          label = "Name (optional)",
          singleLine = true,
        )
        EnergyTextField(
          value = rawText,
          onValueChange = { rawText = it },
          modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 200.dp),
          label = "Paste EQ or FR text",
          singleLine = false,
          maxLines = 8,
        )
      }
    },
    confirmButton = {
      EnergyButton(
        onClick = { onImportText(rawText, name.ifBlank { "Imported" }) },
        enabled = rawText.isNotBlank(),
      ) { Text("Import") }
    },
    dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
