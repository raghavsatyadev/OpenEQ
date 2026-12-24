package io.github.raghavsatyadev.openeq.dsp

/** A parsed file plus everything that was skipped, so the UI can say what was not imported. */
data class ParsedEq(
  val profile: EqProfile,
  val warnings: List<String> = emptyList(),
)

/**
 * EqualizerAPO / Squiglink / AutoEq "ParametricEQ.txt":
 * ```
 * Preamp: -6.2 dB
 * Filter 1: ON PK Fc 105 Hz Gain 7.0 dB Q 0.70
 * ```
 */
internal object ParametricEqText {
  private const val NUMBER = """([-+]?(?:\d+(?:[.,]\d+)?|[.,]\d+)(?:[eE][-+]?\d+)?)"""
  private val preampLine = Regex("""^\s*Preamp\s*:?\s*$NUMBER""", RegexOption.IGNORE_CASE)
  private val filterLine =
    Regex("""^\s*Filter\s*\d*\s*:\s*(ON|OFF)\s+([A-Za-z_]+)(.*)$""", RegexOption.IGNORE_CASE)
  private val freq = Regex("""Fc\s+$NUMBER\s*(k?Hz)?""", RegexOption.IGNORE_CASE)
  private val gain = Regex("""Gain\s+$NUMBER""", RegexOption.IGNORE_CASE)
  private val q = Regex("""\bQ\s+$NUMBER""", RegexOption.IGNORE_CASE)
  private val octaves = Regex("""BW\s+(?:Oct\s+)?$NUMBER""", RegexOption.IGNORE_CASE)
  private const val DEFAULT_SHELF_Q = 0.707

  fun looksLike(text: String): Boolean = text.lineSequence().any { filterLine.containsMatchIn(it) }

  fun parse(
    text: String,
    name: String,
  ): ParsedEq {
    var preamp = 0.0
    val bands = mutableListOf<EqBand>()
    val warnings = mutableListOf<String>()
    text.lineSequence().forEachIndexed { index, raw ->
      val line = raw.trim().trimStart('\uFEFF')
      val pre = preampLine.find(line)
      if (pre != null) {
        val v = number(pre.groupValues[1])
        if (v != null && v.isFinite()) preamp = v.coerceIn(-24.0, 12.0)
        return@forEachIndexed
      }
      val match = filterLine.find(line) ?: return@forEachIndexed
      val (state, token, rest) = match.destructured
      if (token.equals("None", ignoreCase = true)) return@forEachIndexed
      val type = FilterType.fromToken(token)
      if (type == null) {
        warnings += "Line ${index + 1}: filter type \"$token\" is not supported"
        return@forEachIndexed
      }
      val freqMatch = freq.find(rest)
      val frequency =
        freqMatch?.let {
          val value = number(it.groupValues[1]) ?: return@let null
          if (it.groupValues[2].equals("kHz", ignoreCase = true)) value * 1000.0 else value
        }
      if (frequency == null || !frequency.isFinite() || frequency !in 20.0..20_000.0) {
        warnings += "Line ${index + 1}: frequency out of range (20..20000 Hz)"
        return@forEachIndexed
      }
      val width =
        q.find(rest)?.let { number(it.groupValues[1]) }
          ?: octaves.find(rest)?.let { m -> number(m.groupValues[1])?.let(BiquadMath::qFromOctaves) }
          ?: if (type == FilterType.PK) EqBand.DEFAULT_Q else DEFAULT_SHELF_Q
      val parsedGain = gain.find(rest)?.let { number(it.groupValues[1]) }?.takeIf { it.isFinite() } ?: 0.0
      val safeQ = if (width.isFinite() && width > 0.0) width.coerceIn(0.05, 50.0) else EqBand.DEFAULT_Q
      bands +=
        EqBand(
          type = type,
          freq = frequency,
          gain = parsedGain.coerceIn(-24.0, 24.0),
          q = safeQ,
          enabled = state.equals("ON", ignoreCase = true),
        )
    }
    return ParsedEq(EqProfile(name, preamp, bands), warnings)
  }

  fun export(profile: EqProfile): String = buildString {
    append("Preamp: ").append(formatPrecise(profile.preamp, 1, EXPORT_DIGITS)).append(" dB\n")
    profile.bands.forEachIndexed { i, band ->
      append("Filter ").append(i + 1).append(": ").append(if (band.enabled) "ON " else "OFF ")
      append(apoCode(band.type)).append(" Fc ").append(formatCompact(band.freq, EXPORT_DIGITS)).append(" Hz")
      if (band.type.usesGain) append(" Gain ").append(formatPrecise(band.gain, 1, EXPORT_DIGITS)).append(" dB")
      append(" Q ").append(formatPrecise(band.q, 3, EXPORT_DIGITS)).append('\n')
    }
  }

  /** EqualizerAPO's own names: LSC/HSC are the shelves that take a Q. */
  private fun apoCode(type: FilterType): String =
    when (type) {
      FilterType.PK -> "PK"
      FilterType.LSQ -> "LSC"
      FilterType.HSQ -> "HSC"
      FilterType.LPF -> "LPQ"
      FilterType.HPF -> "HPQ"
      FilterType.BPF -> "BP"
      FilterType.NO -> "NO"
      FilterType.APF -> "AP"
    }

  private fun number(text: String): Double? = text.replace(',', '.').toDoubleOrNull()
}
