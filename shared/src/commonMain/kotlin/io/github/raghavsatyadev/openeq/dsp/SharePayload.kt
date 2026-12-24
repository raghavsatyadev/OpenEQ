package io.github.raghavsatyadev.openeq.dsp

/**
 * A profile as a short link that also fits a QR code:
 * `openeq://eq?v=1&n=My%20EQ&p=-6.2&b=LSQ,105,5.5,0.71;PK,3000,-2,1.4;!PK,8000,3,2`.
 * A leading `!` marks a band that is switched off. The query part works on any https page too.
 */
internal object SharePayload {
  const val PREFIX = "openeq://eq?"
  private const val VERSION = "1"
  private const val MAX_BANDS = 64
  private const val UNRESERVED =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"

  fun looksLike(text: String): Boolean {
    val query = query(text) ?: return false
    return query["v"] != null && query["b"] != null
  }

  fun export(profile: EqProfile): String {
    val bands =
      profile.bands.joinToString(";") { band ->
        val parts =
          listOf(
            (if (band.enabled) "" else "!") + band.type.code,
            formatCompact(band.freq, EXPORT_DIGITS),
            formatCompact(band.gain, EXPORT_DIGITS),
            formatCompact(band.q, EXPORT_DIGITS),
          )
        parts.joinToString(",")
      }
    return "${PREFIX}v=$VERSION&n=${encode(profile.name)}" +
      "&p=${formatCompact(profile.preamp, EXPORT_DIGITS)}&b=$bands"
  }

  fun parse(text: String): ParsedEq? {
    val query = query(text) ?: return null
    val rows = query["b"] ?: return null
    val warnings = mutableListOf<String>()
    if (query["v"] != VERSION) warnings += "This link was made by a newer OpenEQ version"
    val bands =
      rows.split(';').filter { it.isNotBlank() }.take(MAX_BANDS).mapNotNull { row ->
        val cells = row.removePrefix("!").split(',')
        val type = FilterType.fromToken(cells[0])
        val freq = cells.getOrNull(1)?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 20.0..20_000.0 }
        val gain = cells.getOrNull(2)?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(-24.0, 24.0)
        val q = cells.getOrNull(3)?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.coerceIn(0.05, 50.0)
        if (type == null || freq == null || gain == null || q == null) {
          warnings += "Skipped band \"$row\""
          null
        } else {
          EqBand(type, freq, gain, q, enabled = !row.startsWith('!'))
        }
      }
    val preamp = query["p"]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(-24.0, 0.0) ?: 0.0
    return ParsedEq(EqProfile(query["n"].orEmpty(), preamp, bands), warnings)
  }

  private fun query(text: String): Map<String, String>? {
    val trimmed = text.trim()
    if ('\n' in trimmed || '?' !in trimmed) return null
    return trimmed
      .substringAfter('?')
      .substringBefore('#')
      .split('&')
      .filter { '=' in it }
      .associate { it.substringBefore('=') to decode(it.substringAfter('=')) }
  }

  private fun encode(text: String): String = buildString {
    for (byte in text.encodeToByteArray()) {
      val value = byte.toInt() and 0xFF
      val char = value.toChar()
      if (char in UNRESERVED) append(char)
      else append('%').append(value.toString(16).uppercase().padStart(2, '0'))
    }
  }

  private fun decode(text: String): String {
    val bytes = ArrayList<Byte>(text.length)
    var i = 0
    while (i < text.length) {
      val hex = if (text[i] == '%') text.drop(i + 1).take(2).toIntOrNull(16) else null
      if (hex != null) {
        bytes += hex.toByte()
        i += 3
      } else {
        val char = if (text[i] == '+') " " else text[i].toString()
        char.encodeToByteArray().forEach { bytes += it }
        i++
      }
    }
    return bytes.toByteArray().decodeToString()
  }
}
