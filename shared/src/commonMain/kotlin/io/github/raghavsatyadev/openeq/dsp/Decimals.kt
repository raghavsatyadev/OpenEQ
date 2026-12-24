package io.github.raghavsatyadev.openeq.dsp

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/** Rounds to [digits] decimals (half away from zero for positives, like the file formats expect). */
fun roundTo(
  value: Double,
  digits: Int,
): Double {
  val scale = 10.0.pow(digits)
  return (value * scale).roundToLong() / scale
}

/** Fixed decimals with a dot in every locale; exported files must not depend on the phone language. */
fun formatDecimal(
  value: Double,
  digits: Int,
): String {
  val scale = 10.0.pow(digits).roundToLong()
  val scaled = (abs(value) * scale).roundToLong()
  val sign = if (value < 0 && scaled != 0L) "-" else ""
  if (digits == 0) return "$sign$scaled"
  val fraction = (scaled % scale).toString().padStart(digits, '0')
  return "$sign${scaled / scale}.$fraction"
}

/** Like [formatDecimal] but without trailing zeros: `105`, `0.7`, `-6.25`. */
fun formatCompact(
  value: Double,
  maxDigits: Int = 3,
): String {
  val text = formatDecimal(value, maxDigits)
  return if ('.' in text) text.trimEnd('0').trimEnd('.') else text
}
