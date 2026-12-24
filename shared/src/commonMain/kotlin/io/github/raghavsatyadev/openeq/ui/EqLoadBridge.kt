package io.github.raghavsatyadev.openeq.ui

import io.github.raghavsatyadev.openeq.dsp.BiquadMath
import io.github.raghavsatyadev.openeq.dsp.EasyEqState
import io.github.raghavsatyadev.openeq.dsp.EqBand
import io.github.raghavsatyadev.openeq.dsp.EqProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** What a loaded EQ replaced, so the user can see the difference and go back. */
data class EqLoadReview(
  val title: String,
  val before: EqSnapshot,
  val after: EqSnapshot,
  /** How the file was converted, when it was not plain parametric bands. */
  val note: String? = null,
)

data class EqSnapshot(
  val name: String,
  val bands: List<EqBand>,
  val preampDb: Double,
  val autoPreamp: Boolean = true,
  val easyEq: EasyEqState = EasyEqState(),
  val tastePresetId: String? = null,
)

/** Puts a saved, imported or shared EQ into the Studio and reports what it changed. */
internal class EqLoadBridge(
  private val state: MutableStateFlow<StudioUiState>,
  private val onEqChanged: () -> Unit,
) {
  fun load(profile: EqProfile, title: String, note: String? = null) {
    val bands = profile.bands.ifEmpty { defaultStarterBands() }
    val autoPreamp = profile.preamp >= 0.0 && bands.any { it.isAudible && it.type.usesGain && it.gain > 0.0 }
    val preamp =
      when {
        autoPreamp -> BiquadMath.autoPreamp(bands)
        profile.preamp.isFinite() -> profile.preamp.coerceIn(-24.0, 0.0)
        else -> 0.0
      }
    val after = EqSnapshot(profile.name.ifBlank { "Imported EQ" }, bands, preamp, autoPreamp)
    state.update { cur ->
      cur
        .applied(after)
        .copy(
          activeDestination = MainDestination.STUDIO,
          iemPicker = null,
          eqReview = EqLoadReview(title, cur.snapshot(), after, note),
        )
    }
    onEqChanged()
  }

  fun dismiss() = state.update { it.copy(eqReview = null) }

  fun undo() {
    val review = state.value.eqReview ?: return
    state.update { it.applied(review.before).copy(eqReview = null, snackbar = "Went back to \"${review.before.name}\"") }
    onEqChanged()
  }

  private fun StudioUiState.snapshot() =
    EqSnapshot(profileName, bands, preampDb, autoPreamp, easyEq, activeTastePresetId)

  private fun StudioUiState.applied(eq: EqSnapshot): StudioUiState {
    val next =
      copy(
        profileName = eq.name,
        bands = eq.bands,
        preampDb = eq.preampDb,
        autoPreamp = eq.autoPreamp,
        easyEq = eq.easyEq,
        activeTastePresetId = eq.tastePresetId,
        selectedBandIndex = eq.bands.indices.firstOrNull(),
      )
    return next.copy(safety = recomputeSafety(next))
  }
}
