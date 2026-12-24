package io.github.raghavsatyadev.openeq.dsp

import kotlinx.serialization.Serializable

/** Every filter shape a supported device or file format can carry. */
@Serializable
enum class FilterType(val code: String, val label: String) {
  PK("PK", "Peaking"),
  LSQ("LSQ", "Low shelf"),
  HSQ("HSQ", "High shelf"),
  LPF("LPF", "Low pass"),
  HPF("HPF", "High pass"),
  BPF("BPF", "Band pass"),
  NO("NO", "Notch"),
  APF("APF", "All pass");

  val isShelf: Boolean
    get() = this == LSQ || this == HSQ

  /** False for shapes whose gain field is ignored (passes, notch, all pass). */
  val usesGain: Boolean
    get() = this == PK || isShelf

  companion object {
    private val aliases: Map<String, FilterType> = buildMap {
      listOf("PK", "PEQ", "PEAK", "PEAKING", "MODAL", "BELL").forEach { put(it, PK) }
      listOf("LS", "LSC", "LSQ", "LOWSHELF", "LOW_SHELF", "LSF").forEach { put(it, LSQ) }
      listOf("HS", "HSC", "HSQ", "HIGHSHELF", "HIGH_SHELF", "HSF").forEach { put(it, HSQ) }
      listOf("LP", "LPQ", "LPF", "LOWPASS").forEach { put(it, LPF) }
      listOf("HP", "HPQ", "HPF", "HIGHPASS").forEach { put(it, HPF) }
      listOf("BP", "BPF", "BANDPASS").forEach { put(it, BPF) }
      listOf("NO", "NOTCH").forEach { put(it, NO) }
      listOf("AP", "APF", "ALLPASS").forEach { put(it, APF) }
    }

    /** The type for a file or device token such as `PK`, `LSC` or `HighShelf`; null when unknown. */
    fun fromToken(token: String): FilterType? = aliases[token.trim().uppercase()]
  }
}

/** One parametric band. [freq] in Hz, [gain] in dB. */
@Serializable
data class EqBand(
  val type: FilterType = FilterType.PK,
  val freq: Double = DEFAULT_FREQ,
  val gain: Double = 0.0,
  val q: Double = DEFAULT_Q,
  val enabled: Boolean = true,
) {
  /** True when the band changes the sound: on, and either has gain or ignores gain. */
  val isAudible: Boolean
    get() = enabled && (!type.usesGain || gain != 0.0)

  companion object {
    const val DEFAULT_FREQ = 1000.0
    const val DEFAULT_Q = 1.0

    /** A flat band used to clear a hardware slot. */
    val Reset = EqBand(type = FilterType.PK, freq = 100.0, gain = 0.0, q = 1.0, enabled = true)
  }
}

/** A named EQ: a preamp in dB plus bands. */
@Serializable
data class EqProfile(
  val name: String = "",
  val preamp: Double = 0.0,
  val bands: List<EqBand> = emptyList(),
) {
  /** The preamp that keeps the loudest boost at or below 0 dB. */
  fun withAutoPreamp(sampleRate: Double = BiquadMath.DEFAULT_SAMPLE_RATE): EqProfile =
    copy(preamp = BiquadMath.autoPreamp(bands, sampleRate))
}

@Serializable data class FrPoint(val freq: Double, val db: Double)
