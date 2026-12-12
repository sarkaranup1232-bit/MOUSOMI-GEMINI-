package com.example.core.voice

/**
 * Sanitizes markdown, code blocks, URLs, tables, and punctuation artifacts before TTS playback
 * so Google Neural Female/Male voices read Bengali & English responses naturally without robotic artifacts.
 */
object SpeechTextSanitizer {

  private val FENCED_CODE_REGEX = Regex("```[\\s\\S]*?```")
  private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
  private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\((https?://[^)]+|[^)]+)\\)")
  private val RAW_URL_REGEX = Regex("https?://[^\\s)]+")
  private val TABLE_DIVIDER_REGEX = Regex("^\\s*\\|?(?:\\s*:?-{2,}:?\\s*\\|)+\\s*$", RegexOption.MULTILINE)
  private val HEADER_PREFIX_REGEX = Regex("^\\s{0,3}#{1,6}\\s*", RegexOption.MULTILINE)
  private val BLOCKQUOTE_PREFIX_REGEX = Regex("^\\s*>+\\s?", RegexOption.MULTILINE)
  private val BULLET_PREFIX_REGEX = Regex("^\\s*(?:[-*•]|\\d+\\.)\\s+", RegexOption.MULTILINE)
  private val SYMBOL_NOISE_REGEX = Regex("[*_~`#|<>^{}\\[\\]\\\\=]+")
  private val EMOJI_AND_PICTOGRAPH_REGEX = Regex("[\\p{So}\\p{Cs}\\uFE0E\\uFE0F\\u200D\\u20E3]+")
  private val MULTI_PUNCT_REGEX = Regex("([!?.]){2,}")
  private val MULTI_SPACE_REGEX = Regex("\\s+")

  fun sanitizeForSpeech(rawMarkdown: String): String {
    if (rawMarkdown.isBlank()) return ""
    var text = rawMarkdown
    text = text.replace(FENCED_CODE_REGEX, ". Code block omitted. ")
    text = text.replace(INLINE_CODE_REGEX, " $1 ")
    text = text.replace(MARKDOWN_LINK_REGEX, "$1")
    text = text.replace(RAW_URL_REGEX) { match ->
      val host =
        match.value
          .removePrefix("https://")
          .removePrefix("http://")
          .substringBefore("/")
          .removePrefix("www.")
      if (host.isNotBlank()) " link to $host " else " link "
    }
    text = text.replace(TABLE_DIVIDER_REGEX, " ")
    text = text.replace(HEADER_PREFIX_REGEX, "")
    text = text.replace(BLOCKQUOTE_PREFIX_REGEX, "")
    text = text.replace(BULLET_PREFIX_REGEX, ". ")
    text = text.replace(EMOJI_AND_PICTOGRAPH_REGEX, " ")
    text = text.replace(SYMBOL_NOISE_REGEX, " ")
    text = text.replace(MULTI_PUNCT_REGEX, "$1")
    text = text.replace(MULTI_SPACE_REGEX, " ").trim()
    return text.trimStart('.', ' ')
  }

  fun isBengaliScript(text: String): Boolean =
    text.count { it.code in 0x0980..0x09FF } >= 2

  /**
   * Detects dominant script in sanitized speech text so Bengali/Hindi/English responses sound natural
   * even when Auto-Language Detection is enabled.
   */
  fun detectDominantLanguageTag(
    text: String,
    fallbackTag: String = "en-US",
  ): String {
    var bengaliCount = 0
    var devanagariCount = 0
    var latinCount = 0
    text.forEach { ch ->
      when (ch.code) {
        in 0x0980..0x09FF -> bengaliCount++
        in 0x0900..0x097F -> devanagariCount++
        in 'a'.code..'z'.code, in 'A'.code..'Z'.code -> latinCount++
      }
    }
    return when {
      bengaliCount >= 3 && bengaliCount >= devanagariCount -> {
        if (fallbackTag.equals("bn-BD", ignoreCase = true)) "bn-BD" else "bn-IN"
      }
      devanagariCount >= 3 -> "hi-IN"
      latinCount >= 3 && (fallbackTag.startsWith("bn", ignoreCase = true) || fallbackTag.startsWith("hi", ignoreCase = true)) ->
        "en-US"
      else -> fallbackTag
    }
  }

  /**
   * Scores an Android TextToSpeech voice name/quality metadata for authentic Google Neural/Network
   * speech output in the requested gender and locale (English & Bengali), avoiding robotic voices.
   */
  fun scoreVoiceCandidate(
    voiceName: String,
    localeLanguage: String,
    targetLanguage: String,
    desiredMale: Boolean,
    isNetworkRequired: Boolean,
    qualityScore: Int = 300,
    latencyScore: Int = 300,
    localeCountry: String = "",
    targetCountry: String = "",
    preferNaturalCloudVoice: Boolean = true,
  ): Int {
    if (!localeLanguage.equals(targetLanguage, ignoreCase = true)) return Int.MIN_VALUE

    val name = voiceName.lowercase()
    var score = 0

    // Prefer exact regional match (e.g. bn-IN vs bn-BD, en-US vs en-IN)
    if (targetCountry.isNotBlank() && localeCountry.equals(targetCountry, ignoreCase = true)) {
      score += 95
    }

    val isNeuralOrCloudTag =
      name.contains("wavenet") ||
        name.contains("neural") ||
        name.contains("chirp") ||
        name.contains("studio") ||
        name.contains("hd") ||
        name.contains("network")

    if (preferNaturalCloudVoice) {
      // Strongly prioritize expressive Google Neural / Network / WaveNet voices over robotic local ones
      if (isNeuralOrCloudTag) score += 210
      if (isNetworkRequired && qualityScore >= 300) score += 120
      else if (!isNetworkRequired && qualityScore >= 400) score += 75
      else if (!isNetworkRequired) score += 35
      if (name.contains("local") && qualityScore < 400) score -= 20
    } else {
      if (!isNetworkRequired) score += 140 else score -= 25
      if (name.contains("local")) score += 50
      if (isNeuralOrCloudTag) score += 40
    }
    if (name.contains("google") || name.contains("-x-")) score += 45

    // Prefer Android VOICE_QUALITY_HIGH (400) / VERY_HIGH (500)
    score += (qualityScore / 3).coerceIn(0, 170)
    if (latencyScore <= 200) score += 20

    val looksMale =
      name.contains("male") ||
        name.contains("-m-") ||
        name.endsWith("-m") ||
        name.contains("_m_") ||
        name.contains("iom") ||
        name.contains("tpd") ||
        name.contains("gba") ||
        name.contains("iol") ||
        name.contains("x-inm") ||
        name.contains("x-bdm") ||
        name.contains("x-bnm") ||
        name.contains("x-end") ||
        name.contains("x-ene-m") ||
        name.contains("sfg-m") ||
        name.contains("puck") ||
        name.contains("charon") ||
        name.contains("fenrir")

    val looksFemale =
      name.contains("female") ||
        name.contains("-f-") ||
        name.endsWith("-f") ||
        name.contains("_f_") ||
        name.contains("sfg") ||
        name.contains("iob") ||
        name.contains("tpf") ||
        name.contains("tpc") ||
        name.contains("x-inf") ||
        name.contains("x-bdf") ||
        name.contains("x-bnf") ||
        name.contains("x-bnx") ||
        name.contains("x-ban") ||
        name.contains("x-enc") ||
        name.contains("x-ene") ||
        name.contains("aoede") ||
        name.contains("kore") ||
        name.contains("leda") ||
        name.contains("zephyr")

    if (desiredMale) {
      if (looksMale) score += 210
      if (looksFemale && !looksMale) score -= 160
    } else {
      if (looksFemale) score += 210
      if (looksMale && !looksFemale) score -= 160
    }

    // Strongly penalize robotic legacy synthesizers or low-bitrate compact voices
    if (
      name.contains("espeak") ||
      name.contains("robot") ||
      name.contains("pico") ||
      name.contains("compact") ||
      name.contains("legacy")
    ) {
      score -= 340
    }
    return score
  }
}
