package io.github.raghavsatyadev.openeq.dsp

/**
 * A profile as a link that also fits a QR code:
 * `https://raghavsatyadev.github.io/openeq/eq/#v=1&n=My%20EQ&p=-6.2&b=LSQ,105,5.5,0.71;!PK,8000,3,2`.
 * A leading `!` marks a band that is switched off. The data sits after `#`, so a browser never sends
 * it to the server. Older versions shared `openeq://eq?...`, which still opens. The page
 * `openeq/eq/share.js` on that site reads the same format: change both together.
 */
internal object SharePayload {
  private const val PREFIX = "https://raghavsatyadev.github.io/openeq/eq/#"
  private const val VERSION = "1"
  private const val MAX_BANDS = 64
  private const val MAX_NAME = 80
  private const val MAX_LINK = 16_384
  private const val MAX_WARNING_ROW = 40
  private val address =
    Regex("^(?:https://raghavsatyadev\\.github\\.io(?-i:/openeq/eq)|openeq://eq)/?(?=[?#]|$)", RegexOption.IGNORE_CASE)
  private const val UNRESERVED =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"

  /** True for any link addressed to the share page or the app scheme, even when its data is broken. */
  fun isShareAddress(text: String): Boolean = tail(text) != null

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
    return "${PREFIX}v=$VERSION&n=${encode(cleanName(profile.name))}" +
      "&p=${formatCompact(profile.preamp, EXPORT_DIGITS)}&b=$bands"
  }

  /** Null when [text] is not a share link or none of its bands can be read. */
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
          warnings += "Skipped band \"${row.take(MAX_WARNING_ROW)}\""
          null
        } else {
          EqBand(type, freq, gain, q, enabled = !row.startsWith('!'))
        }
      }
    if (bands.isEmpty() && rows.isNotBlank()) return null
    val preamp = query["p"]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(-24.0, 0.0) ?: 0.0
    return ParsedEq(EqProfile(cleanName(query["n"].orEmpty()), preamp, bands), warnings)
  }

  /** What follows the address (`#...`, `?...` or nothing), or null when the address is not ours. */
  private fun tail(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.length > MAX_LINK || '\n' in trimmed) return null
    return address.find(trimmed)?.let { trimmed.substring(it.range.last + 1) }
  }

  /** The fragment wins over the query, so a tracking parameter added on the way does no harm. */
  private fun query(text: String): Map<String, String>? {
    val tail = tail(text) ?: return null
    val fragment = fields(tail.substringAfter('#', ""))
    return if ("b" in fragment) fragment else fields(tail.substringBefore('#').removePrefix("?"))
  }

  private fun fields(text: String): Map<String, String> =
    text
      .split('&')
      .filter { '=' in it }
      .associate { it.substringBefore('=') to decode(it.substringAfter('=')) }

  /** Drops control and text-direction characters, which could fake what the app shows. */
  private fun cleanName(name: String): String {
    val short = name.filterNot { it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069' }.trim().take(MAX_NAME)
    return if (short.lastOrNull()?.isHighSurrogate() == true) short.dropLast(1) else short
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
      val high = if (text[i] == '%') text.getOrNull(i + 1)?.digitToIntOrNull(16) else null
      val low = if (high != null) text.getOrNull(i + 2)?.digitToIntOrNull(16) else null
      if (high != null && low != null) {
        bytes += (high * 16 + low).toByte()
        i += 3
      } else {
        // A character outside the basic plane is two chars that only encode as a pair.
        val size = if (text[i].isHighSurrogate() && text.getOrNull(i + 1)?.isLowSurrogate() == true) 2 else 1
        val part = if (text[i] == '+') " " else text.substring(i, i + size)
        part.encodeToByteArray().forEach { bytes += it }
        i += size
      }
    }
    return bytes.toByteArray().decodeToString()
  }
}
