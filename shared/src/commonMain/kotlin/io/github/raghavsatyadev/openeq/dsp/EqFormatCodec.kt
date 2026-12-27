package io.github.raghavsatyadev.openeq.dsp

/** What a pasted text or opened file turned out to be. */
sealed interface ImportedContent {
  data class Profiles(val items: List<ParsedEq>) : ImportedContent

  /** A GraphicEQ preset is a curve, not bands; [EqFormatCodec.fitGraphicEq] converts it. */
  data class GraphicEq(val name: String, val curve: List<FrPoint>) : ImportedContent

  data class Measurement(val curve: FrCurve) : ImportedContent

  data class Unknown(val reason: String) : ImportedContent
}

/** Reads and writes every EQ and measurement format OpenEQ knows. */
object EqFormatCodec {
  const val BROKEN_LINK = "This link has no readable EQ. Ask for a new link."

  /** Detects the format of [text]; [name] is used when the content carries no name of its own. */
  fun import(
    text: String,
    name: String = "Imported",
  ): ImportedContent {
    if (text.isBlank()) return ImportedContent.Unknown("The file is empty")
    if (SharePayload.looksLike(text)) {
      SharePayload.parse(text)?.let { return profiles(listOf(it), name) }
    }
    if (SharePayload.isShareAddress(text)) return ImportedContent.Unknown(BROKEN_LINK)
    if (PowerampJson.looksLike(text)) {
      val presets = PowerampJson.parse(text)
      if (presets.isNotEmpty()) return profiles(presets, name)
    }
    if (GraphicEqText.looksLike(text)) {
      val curve = GraphicEqText.parse(text)
      if (curve.isNotEmpty()) return ImportedContent.GraphicEq(name, curve)
    }
    if (ParametricEqText.looksLike(text)) {
      return profiles(listOf(ParametricEqText.parse(text, name)), name)
    }
    FrText.parse(text, name)?.let {
      return ImportedContent.Measurement(it)
    }
    return ImportedContent.Unknown("No EQ filters or frequency response rows were found")
  }

  private fun profiles(
    items: List<ParsedEq>,
    fallbackName: String,
  ): ImportedContent =
    ImportedContent.Profiles(
      items.map {
        if (it.profile.name.isBlank()) it.copy(profile = it.profile.copy(name = fallbackName))
        else it
      }
    )

  fun parseParametric(
    text: String,
    name: String = "Imported",
  ): ParsedEq = ParametricEqText.parse(text, name)

  /** EqualizerAPO / Squiglink / AutoEq `ParametricEQ.txt`. */
  fun toParametricText(profile: EqProfile): String = ParametricEqText.export(profile)

  fun parseMeasurement(
    text: String,
    name: String,
  ): FrCurve? = FrText.parse(text, name)

  fun toMeasurementText(curve: FrCurve): String = FrText.export(curve)

  fun parseGraphicEq(text: String): List<FrPoint> = GraphicEqText.parse(text)

  /** Wavelet's 127-band `GraphicEQ.txt`, preamp included. */
  fun toGraphicEqText(profile: EqProfile): String = GraphicEqText.export(profile)

  /**
   * Parametric bands that follow a GraphicEQ preset. These files have the preamp baked into every
   * point, so the level most of the curve sits at becomes the preamp and the bands keep the tone.
   */
  suspend fun fitGraphicEq(
    content: ImportedContent.GraphicEq,
    config: AutoEqConfig = AutoEqConfig(maxFreq = 20_000.0),
  ): AutoEqResult {
    val level = FrMath.sample(content.curve, BiquadMath.logGrid()).sorted().let { it[it.size / 2] }
    val shape = content.curve.map { it.copy(db = it.db - level) }
    val fitted = AutoEqSolver.fitCurve(shape, config, content.name)
    return fitted.copy(profile = fitted.profile.copy(preamp = minOf(fitted.profile.preamp, level)))
  }

  fun parsePoweramp(text: String): List<ParsedEq> = PowerampJson.parse(text)

  fun toPowerampJson(vararg profiles: EqProfile): String = PowerampJson.export(profiles.toList())

  fun parseShareLink(text: String): ParsedEq? = SharePayload.parse(text)

  /** True for a link addressed to OpenEQ, also one whose EQ data is missing or broken. */
  fun isShareAddress(text: String): Boolean = SharePayload.isShareAddress(text)

  /** `https://raghavsatyadev.github.io/openeq/eq/#...`, short enough for a QR code. */
  fun toShareLink(profile: EqProfile): String = SharePayload.export(profile)
}
