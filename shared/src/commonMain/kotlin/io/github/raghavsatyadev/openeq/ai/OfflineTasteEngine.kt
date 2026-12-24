package io.github.raghavsatyadev.openeq.ai

import io.github.raghavsatyadev.openeq.device.DeviceConstraints

/**
 * Always-available deterministic perceptual tuner using strict word-boundary matching so
 * substrings like "ss" never collide with "bass" or "less".
 */
object OfflineTasteEngine {
  private val positiveCues =
    listOf(
      "more", "boost", "extra", "add", "increase", "heavier", "stronger", "richer",
      "higher", "up", "plus", "punchier", "warmer", "brighter", "crisper", "clearer", "forward", "louder",
    )
  private val negativeCues =
    listOf(
      "less", "reduce", "lower", "cut", "tame", "soften", "decrease", "minus", "no", "not",
      "don't", "dont", "without", "avoid", "drop", "too", "fix", "remove", "dial back", "calm",
    )
  private val clauseSplitter =
    Regex("""[,;.\n]|\b(?:and|but|with|without|while|except)\b|(?=\b(?:more|less|reduce|boost|tame|cut|add|lower|no|not|without)\b)""")

  fun generate(
    prompt: String,
    constraints: DeviceConstraints? = null,
    experimentalDevice: Boolean = false,
    sendsPreamp: Boolean = true,
  ): TasteGenerationResult {
    val raw = buildRawPresets(prompt)
    return TasteGenerationResult(
      presets = PerceptualCompiler.compile(raw, constraints, experimentalDevice, sendsPreamp),
      engineLabel = "Offline Acoustic Engine",
      note = null,
    )
  }

  internal fun buildRawPresets(prompt: String): List<RawTastePreset> {
    val base = parsePrompt(prompt)
    val effective =
      if (base.isFlat) {
        PerceptualDeltas(subBass = 2.0, midBass = 1.0, clarity = 1.0, air = 0.8)
      } else {
        base
      }
    return listOf(
      RawTastePreset("Subtle Polish", "Subtle", PerceptualCompiler.summarize(effective.scaled(0.55)), effective.scaled(0.55)),
      RawTastePreset("Balanced Taste", "Balanced", PerceptualCompiler.summarize(effective.scaled(1.0)), effective.scaled(1.0)),
      RawTastePreset("Bold Signature", "Bold", PerceptualCompiler.summarize(effective.scaled(1.45)), effective.scaled(1.45)),
    )
  }

  private fun parsePrompt(prompt: String): PerceptualDeltas {
    var subBass = 0.0
    var midBass = 0.0
    var warmth = 0.0
    var vocalPresence = 0.0
    var clarity = 0.0
    var sibilance = 0.0
    var air = 0.0

    val normalized = prompt.lowercase().replace("without ", "without_cue ")
    val clauses = normalized.split(clauseSplitter).map { it.replace("without_cue", "without").trim() }.filter { it.isNotEmpty() }

    for (clause in clauses) {
      val dir = directionOf(clause)

      // Whole sound signatures (independent checks so combined phrases like "warm smooth" both apply)
      if (hasAny(clause, "v-shape", "v shape", "vshape")) {
        subBass += 3.0 * dir; midBass += 2.0 * dir; vocalPresence -= 1.0 * dir; clarity += 1.8 * dir; air += 2.2 * dir
      }
      if (hasAny(clause, "harman")) {
        subBass += 3.0 * dir; warmth -= 1.0 * dir; vocalPresence += 1.5 * dir; air += 1.0 * dir
      }
      if (hasAny(clause, "warm", "warmer", "cozy", "lush", "analog")) {
        subBass += 1.5 * dir; midBass += 2.0 * dir; warmth += 2.0 * dir; clarity -= 1.0 * dir; air -= 1.2 * dir
      }
      if (hasAny(clause, "fatigue", "fatiguing")) {
        // Fatigue always implies taming upper-mid/treble glare, even in "less fatigue" or "no fatigue".
        vocalPresence -= 1.2; clarity -= 1.8; sibilance -= 2.5; air -= 1.6
      }
      if (hasAny(clause, "relaxed", "relax", "smooth", "smoother", "dark", "darker", "chill")) {
        warmth += 1.2 * dir; vocalPresence -= 1.2 * dir; clarity -= 1.8 * dir; sibilance -= 2.5 * dir; air -= 1.8 * dir
      }
      if (hasAny(clause, "bright", "brighter", "sparkle", "sparkly", "crisp", "crisper", "analytical")) {
        clarity += 2.2 * dir; air += 2.5 * dir
      }
      if (hasAny(clause, "gaming", "footstep", "footsteps", "fps")) {
        subBass -= 2.0; midBass -= 1.5; warmth -= 1.5; vocalPresence += 2.0; clarity += 2.8; air += 1.5
      }
      if (hasAny(clause, "podcast", "speech", "call", "calls")) {
        subBass -= 2.5; warmth -= 1.0; vocalPresence += 2.8; clarity += 1.5; sibilance -= 1.2
      }
      if (hasAny(clause, "neutral", "flat", "studio", "reference")) {
        subBass += 0.5; warmth -= 0.8; vocalPresence += 0.5; sibilance -= 0.8
      }

      // Specific acoustic regions (strict word boundaries — zero substring collisions)
      val hasSub = hasAny(clause, "sub-bass", "sub bass", "subbass", "rumble")
      val hasMidBass = hasAny(clause, "mid-bass", "mid bass", "midbass", "punch", "punchy", "punchier", "kick", "impact")
      if (hasSub) {
        subBass += 3.2 * dir
      } else if (!hasMidBass && hasAny(clause, "bass", "low end", "lows", "thump", "slam")) {
        subBass += 2.8 * dir
        midBass += 2.0 * dir
      }
      if (hasMidBass) {
        midBass += 2.6 * dir
      }
      if (hasAny(clause, "mud", "muddy", "boomy", "bloat", "bloated")) {
        midBass -= 2.0; warmth -= 2.5
      }
      if (hasAny(clause, "thin", "hollow")) {
        warmth += 2.2
      } else if (hasAny(clause, "body", "fuller", "full")) {
        warmth += 2.0 * dir
      }
      if (hasAny(clause, "shout", "shouty", "honk", "honky", "nasal")) {
        vocalPresence -= 2.5
      } else if (hasAny(clause, "vocal", "vocals", "voice", "voices", "mids", "midrange", "singer", "intimate")) {
        vocalPresence += 2.2 * dir
      }
      if (hasAny(clause, "detail", "details", "detailed", "clarity", "resolution", "treble", "highs", "microdetail")) {
        clarity += 2.2 * dir
        air += 1.8 * dir
        if (dir < 0) sibilance -= 1.5
      }
      if (hasAny(clause, "sibilance", "sibilant", "harsh", "harshness", "piercing", "sharp", "sharpness", "ess", "essing")) {
        // Both "less harsh" and "harsh" aim to tame sibilance unless explicitly boosted.
        val sibDir = if (hasAny(clause, "more", "boost", "add")) 1.0 else -1.0
        sibilance += 3.0 * sibDir
        clarity += 1.2 * sibDir
      }
      if (hasAny(clause, "air", "airy", "airier", "stage", "soundstage", "open", "space")) {
        air += 2.4 * dir
      }
    }

    return PerceptualDeltas(subBass, midBass, warmth, vocalPresence, clarity, sibilance, air).clamped()
  }

  private fun directionOf(clause: String): Double {
    // Explicit negation wins over comparative adjectives like "not brighter" or "less forward".
    val hasNeg = negativeCues.any { containsWord(clause, it) }
    return if (hasNeg) -1.0 else 1.0
  }

  private fun hasAny(text: String, vararg words: String): Boolean = words.any { containsWord(text, it) }

  private fun containsWord(text: String, word: String): Boolean {
    var from = 0
    while (from < text.length) {
      val idx = text.indexOf(word, from)
      if (idx < 0) return false
      val beforeOk = idx == 0 || !text[idx - 1].isLetter()
      val end = idx + word.length
      val afterOk = end >= text.length || !text[end].isLetter()
      if (beforeOk && afterOk) return true
      from = idx + 1
    }
    return false
  }
}
