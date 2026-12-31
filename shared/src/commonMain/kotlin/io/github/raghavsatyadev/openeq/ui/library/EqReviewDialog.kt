package io.github.raghavsatyadev.openeq.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.openeq.ai.OfflineTasteEngine
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.formatCompact
import io.github.raghavsatyadev.openeq.dsp.formatFreqHz
import io.github.raghavsatyadev.openeq.dsp.formatSigned
import io.github.raghavsatyadev.openeq.ui.EqLoadReview
import io.github.raghavsatyadev.openeq.ui.EqSnapshot
import io.github.raghavsatyadev.openeq.ui.components.ResponseMiniChart
import io.github.raghavsatyadev.openeq.ui.components.toneLevels
import io.github.raghavsatyadev.openeq.ui.defaultStarterBands
import io.github.raghavsatyadev.openeq.ui.theme.OpenEqPreview

/** Shown right after an EQ is loaded: what it changed, with a way back. */
@Composable
fun EqReviewDialog(
  review: EqLoadReview,
  showBands: Boolean,
  linkedDevice: String?,
  onUndo: () -> Unit,
  onKeep: () -> Unit,
) {
  val before = review.before
  val after = review.after
  val newBands = remember(review) { after.bands.filter { it.isAudible } }
  val sameSound = remember(review) { newBands == before.bands.filter { it.isAudible } && after.preampDb == before.preampDb }
  EnergyDialog(
    onDismissRequest = onKeep,
    title = { Text(review.title) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (sameSound) {
          Text("Nothing changed: this EQ matches the one you already had.")
        } else {
          Text("Solid line: now. Dashed line: before, \"${before.name}\".", style = MaterialTheme.typography.bodySmall)
        }
        ResponseMiniChart(after.bands, previousBands = before.bands, chartHeight = 120.dp)
        if (!sameSound) {
          val changes = remember(review) { toneLevels(before.bands).zip(toneLevels(after.bands)) }
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Bass", "Mids", "Treble").zip(changes).forEach { (label, change) -> ChangeRow(label, change.first, change.second) }
            ChangeRow("Preamp", before.preampDb, after.preampDb)
          }
        }
        review.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (linkedDevice != null) {
          Text("$linkedDevice keeps its old EQ until you save this one to it.", style = MaterialTheme.typography.bodySmall)
        }
        if (showBands && newBands.isNotEmpty()) {
          EnergyDivider()
          Text("Bands now in use: ${newBands.size}", style = MaterialTheme.typography.titleSmall)
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { newBands.forEach { BandRow(it) } }
        }
      }
    },
    confirmButton = { EnergyButton(onClick = onKeep) { Text("Keep") } },
    dismissButton = { if (!sameSound) EnergyGhostButton(onClick = onUndo) { Text("Undo") } },
  )
}

@Composable
private fun ChangeRow(label: String, before: Double, after: Double) =
  LabelledRow(label, if (before == after) "${formatSigned(after)} dB, same" else "${formatSigned(before)} → ${formatSigned(after)} dB")

@Composable
private fun BandRow(band: EqBand) {
  val gain = if (band.type.usesGain) "${formatSigned(band.gain)} dB · " else ""
  LabelledRow("${formatFreqHz(band.freq)} Hz ${band.type.label.lowercase()}", "${gain}Q ${formatCompact(band.q)}")
}

@Composable
private fun LabelledRow(label: String, value: String) =
  Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    Text(
      value,
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      fontWeight = FontWeight.SemiBold,
    )
  }

@Preview(name = "EQ Review Beginner Light", widthDp = 412, heightDp = 700)
@Composable
private fun EqReviewBeginnerPreview() = ReviewPreview(dark = false, showBands = false)

@Preview(name = "EQ Review Advanced Dark", widthDp = 412, heightDp = 900)
@Composable
private fun EqReviewAdvancedPreview() = ReviewPreview(dark = true, showBands = true)

@Composable
private fun ReviewPreview(dark: Boolean, showBands: Boolean) =
  OpenEqPreview(dark = dark) {
    val preset = OfflineTasteEngine.generate("more bass, less details").presets[1]
    EqReviewDialog(
      review =
        EqLoadReview(
          title = "Imported EQ \"Bass Line\"",
          before = EqSnapshot("Custom EQ", defaultStarterBands(), 0.0),
          after = EqSnapshot("Bass Line", preset.bands, -4.5),
          note = "The file has 127 graphic EQ points. OpenEQ turned them into 4 bands that follow it within 0.2 dB on average.",
        ),
      showBands = showBands,
      linkedDevice = "FiiO KA17",
      onUndo = {},
      onKeep = {},
    )
  }
