package com.xappuep.familybudget.data.voice

/**
 * Port of PWA `normalizeVoiceHabitPhrase` fallback (without `normalizeVoiceText` hook).
 * Used to verify `normalizedPhrase` compatibility on import.
 */
object VoiceHabitPhraseNormalizer {
    fun normalize(phrase: String): String =
        phrase
            .lowercase()
            .replace('ё', 'е')
            .replace('\u00a0', ' ')
            .replace(Regex("""[«»"']"""), "")
            .replace(Regex("""[.,!?;:()\[\]{}]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
