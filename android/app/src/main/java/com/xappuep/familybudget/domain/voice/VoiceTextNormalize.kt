package com.xappuep.familybudget.domain.voice

/**
 * Port of PWA `normalizeVoiceText` with one Android-safe improvement:
 * digit decimal separators (`350,50` / `12.5`) are preserved for amount parsing.
 * Habit import still uses [com.xappuep.familybudget.data.voice.VoiceHabitPhraseNormalizer] unchanged.
 */
object VoiceTextNormalize {
    fun normalize(text: String?): String {
        var value = text.orEmpty()
        // Protect money decimals before stripping punctuation (PWA strips "," / ".").
        value =
            value.replace(Regex("""(\d)[.,](\d{1,2})(?!\d)""")) { m ->
                m.groupValues[1] + "\u0001" + m.groupValues[2]
            }
        value =
            value
                .lowercase()
                .replace('ё', 'е')
                .replace('\u00a0', ' ')
                .replace(Regex("""[«»"']"""), "")
                .replace(Regex("""[.,!?;:()\[\]{}]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        return value.replace("\u0001", ".")
    }

    fun tokenize(normalized: String): List<String> =
        normalized.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
}
