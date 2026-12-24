package io.github.raghavsatyadev.openeq.dsp

/**
 * Frequency response `.txt` / `.csv` files from AudioTools, REW, AutoEq and Squiglink: one
 * `frequency level [phase]` row per line, split by tab, space, comma or semicolon, with any header.
 */
internal object FrText {
  private val whitespace = Regex("""[\s\u00A0]+""")
  private const val MIN_POINTS = 5

  fun parse(
    text: String,
    name: String,
  ): FrCurve? {
    val points = text.lineSequence().mapNotNull(::row).toList()
    val clean = FrMath.clean(points)
    return if (clean.size < MIN_POINTS) null else FrCurve(name = name, points = clean)
  }

  private fun row(raw: String): FrPoint? {
    val line = raw.trim().trimStart('\uFEFF')
    if (line.isEmpty() || line[0] == '*' || line[0] == '#') return null
    val cells = split(line)
    if (cells.size < 2) return null
    val freq = cells[0].toDoubleOrNull() ?: return null
    val db = cells[1].toDoubleOrNull() ?: return null
    // 5 Hz to 100 kHz covers every rig; rows outside are header numbers or calibration notes.
    return if (freq in 5.0..100_000.0 && db.isFinite()) FrPoint(freq, db) else null
  }

  private fun split(line: String): List<String> {
    fun cut(vararg separators: Char) =
      line.split(*separators).map { it.trim().trim('"') }.filter { it.isNotEmpty() }
    if ('\t' in line || ';' in line) {
      // A comma next to tabs or semicolons is a decimal comma.
      return cut('\t', ';').flatMap { it.split(whitespace) }.map { it.replace(',', '.') }
    }
    if (' ' !in line) return cut(',')
    val bySpace = line.split(whitespace)
    val decimalCommas = ',' in line && bySpace.all { !it.endsWith(',') }
    return if (decimalCommas) bySpace.map { it.replace(',', '.') }
    else line.replace(',', ' ').split(whitespace).map { it.trim('"') }.filter { it.isNotEmpty() }
  }

  fun export(curve: FrCurve): String = buildString {
    append("* ").append(curve.displayName).append(" (exported by OpenEQ)\n")
    append("* Freq(Hz)\tSPL(dB)\n")
    curve.points.forEach {
      append(formatDecimal(it.freq, 2)).append('\t').append(formatDecimal(it.db, 2)).append('\n')
    }
  }
}

/** Wavelet's `GraphicEQ: 20 -1.1; 21 -0.9; ...` with its fixed 127 frequencies. */
internal object GraphicEqText {
  val frequencies: IntArray =
    intArrayOf(
      20, 21, 22, 23, 24, 26, 27, 29, 30, 32, 34, 36, 38, 40, 43, 45, 48, 50, 53, 56, 59, 63, 66,
      70, 74, 78, 83, 87, 92, 97, 103, 109, 115, 121, 128, 136, 143, 151, 160, 169, 178, 188, 199,
      210, 222, 235, 248, 262, 277, 292, 309, 326, 345, 364, 385, 406, 429, 453, 479, 506, 534, 565,
      596, 630, 665, 703, 743, 784, 829, 875, 924, 977, 1032, 1090, 1151, 1216, 1284, 1357, 1433,
      1514, 1599, 1689, 1784, 1885, 1991, 2103, 2221, 2347, 2479, 2618, 2766, 2921, 3086, 3260,
      3443, 3637, 3842, 4058, 4287, 4528, 4783, 5052, 5337, 5637, 5955, 6290, 6644, 7018, 7414,
      7831, 8272, 8738, 9230, 9749, 10298, 10878, 11490, 12137, 12821, 13543, 14305, 15110, 15961,
      16860, 17809, 18812, 19871,
    )

  fun looksLike(text: String): Boolean = text.contains("GraphicEQ", ignoreCase = true)

  fun export(profile: EqProfile): String {
    val freqs = DoubleArray(frequencies.size) { frequencies[it].toDouble() }
    val levels = BiquadMath.response(profile.bands, freqs, profile.preamp)
    val pairs = frequencies.indices.joinToString("; ") {
      "${frequencies[it]} ${formatDecimal(levels[it], 1)}"
    }
    return "GraphicEQ: $pairs"
  }

  /** The preset's curve; turn it into bands with [AutoEqSolver.fitCurve]. */
  fun parse(text: String): List<FrPoint> {
    val line = text.lineSequence().firstOrNull { looksLike(it) } ?: return emptyList()
    val points =
      line.substringAfter(':').split(';').mapNotNull { pair ->
        val cells = pair.trim().split(' ', '\t').filter { it.isNotEmpty() }
        val freq = cells.getOrNull(0)?.toDoubleOrNull()
        val db = cells.getOrNull(1)?.toDoubleOrNull()
        if (freq == null || db == null) null else FrPoint(freq, db)
      }
    return FrMath.clean(points)
  }
}
