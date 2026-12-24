package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/** Rounds to [digits] decimals (half away from zero for positives, like the file formats expect). */
fun roundTo(
  value: Double,
  digits: Int,
): Double {
  if (!value.isFinite()) return 0.0
  val scale = 10.0.pow(digits)
  return (value * scale).roundToLong() / scale
}

/** Fixed decimals with a dot in every locale; exported files must not depend on the phone language. */
fun formatDecimal(
  value: Double,
  digits: Int,
): String {
  if (!value.isFinite()) return if (digits <= 0) "0" else "0." + "0".repeat(digits)
  val scale = 10.0.pow(digits).roundToLong()
  val scaled = (abs(value) * scale).roundToLong()
  val sign = if (value < 0 && scaled != 0L) "-" else ""
  if (digits == 0) return "$sign$scaled"
  val fraction = (scaled % scale).toString().padStart(digits, '0')
  return "$sign${scaled / scale}.$fraction"
}

/**
 * Shows a stored value as it is: at least [minDigits] decimals, more only when the value has them.
 * `3` -> `3.0`, `-6.24` -> `-6.24`.
 */
fun formatPrecise(
  value: Double,
  minDigits: Int = 1,
  maxDigits: Int = 3,
): String {
  val compact = formatCompact(value, maxDigits)
  val decimals = if ('.' in compact) compact.length - compact.indexOf('.') - 1 else 0
  return if (decimals >= minDigits) compact else formatDecimal(value, minDigits)
}

/** [formatPrecise] with a leading `+` for boosts. */
fun formatSigned(value: Double): String = (if (value > 0) "+" else "") + formatPrecise(value)

/** Most decimals an exported file keeps; imported values survive a round trip. */
internal const val EXPORT_DIGITS = 4

/** Like [formatDecimal] but without trailing zeros: `105`, `0.7`, `-6.25`. */
fun formatCompact(
  value: Double,
  maxDigits: Int = 3,
): String {
  val text = formatDecimal(value, maxDigits)
  return if ('.' in text) text.trimEnd('0').trimEnd('.') else text
}

/** Whole-Hz readout for UI sliders and band summaries (`54.74` -> `55`, `2399.8` -> `2400`). */
fun formatFreqHz(hz: Double): String = formatDecimal(roundTo(hz, 0), 0)

/** Compact whole-Hz chip readout (`54.74` -> `55`, `2399.8` -> `2.4k`, `2750` -> `2.75k`, `10000` -> `10k`). */
fun formatFreqCompact(hz: Double): String {
  val whole = roundTo(hz, 0)
  return if (whole >= 1000.0) "${formatCompact(whole / 1000.0, 2)}k" else formatDecimal(whole, 0)
}
