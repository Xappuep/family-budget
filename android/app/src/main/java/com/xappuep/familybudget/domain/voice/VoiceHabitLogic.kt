package com.xappuep.familybudget.domain.voice

import java.util.UUID
import java.util.regex.Pattern

/**
 * Port of PWA voice-habits.js match / upsert / candidate (pure).
 */
object VoiceHabitLogic {
    private val GENERIC_WORDS =
        setOf(
            "расход", "доход", "купил", "купила", "потратил", "потратила", "потратили",
            "заплатил", "заплатила", "оплатил", "оплатила", "получил", "получила", "получили",
            "поступило", "пришло", "сегодня", "вчера", "позавчера", "рублей", "рубля", "руб", "р",
            "счет", "счета", "карта", "карты", "карту", "карточка", "кошелек",
            "основной", "основного", "основную", "комментарий", "примечание",
            "с", "со", "на", "от", "из", "и", "в", "по",
        )

    fun phraseMatchesText(
        normalizedPhrase: String,
        normalizedText: String,
    ): Boolean {
        val phrase = VoiceTextNormalize.normalize(normalizedPhrase)
        val text = VoiceTextNormalize.normalize(normalizedText)
        if (phrase.isEmpty() || text.isEmpty()) return false
        val escaped = Pattern.quote(phrase)
        return Pattern.compile("(?:^|\\s)$escaped(?:\\s|$)").matcher(text).find()
    }

    fun findMatch(
        mappings: List<VoiceHabitRef>,
        text: String,
    ): VoiceHabitRef? {
        val normalizedText = VoiceTextNormalize.normalize(text)
        if (normalizedText.isEmpty() || mappings.isEmpty()) return null
        return mappings
            .filter {
                phraseMatchesText(it.normalizedPhrase.ifBlank { it.phrase }, normalizedText)
            }
            .maxByOrNull { (it.normalizedPhrase.ifBlank { it.phrase }).length }
    }

    fun isGenericToken(token: String): Boolean {
        val value = VoiceTextNormalize.normalize(token)
        return value.isEmpty() || value in GENERIC_WORDS
    }

    fun isGenericPhrase(phrase: String): Boolean {
        val tokens = VoiceTextNormalize.tokenize(VoiceTextNormalize.normalize(phrase))
        if (tokens.isEmpty()) return true
        return tokens.all { isGenericToken(it) }
    }

    fun extractCandidate(
        normalizedText: String,
        removeTexts: List<String>,
    ): String {
        var working = VoiceTextNormalize.normalize(normalizedText)
        if (working.isEmpty()) return ""
        val removals =
            removeTexts
                .map { VoiceTextNormalize.normalize(it) }
                .filter { it.isNotEmpty() }
                .sortedByDescending { it.length }
        for (chunk in removals) {
            val escaped = Pattern.quote(chunk)
            working =
                Pattern.compile("(?:^|\\s)$escaped(?:\\s|$)")
                    .matcher(working)
                    .replaceAll(" ")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
        }
        working =
            working
                .replace(Regex("""(?:^|\s)(?:комментарий|примечание)\s+.+$"""), " ")
                .replace(Regex("""\d+(?:[.,]\d+)?"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        val tokens =
            working
                .split(" ")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !isGenericToken(it) }
        if (tokens.isEmpty() || tokens.size > 3) return ""
        val phrase = tokens.joinToString(" ")
        if (isGenericPhrase(phrase)) return ""
        return phrase
    }

    data class UpsertResult(
        val list: List<VoiceHabitRef>,
        val changed: Boolean,
        val upserted: VoiceHabitRef?,
    )

    fun upsert(
        mappings: List<VoiceHabitRef>,
        phrase: String,
        category: String,
        nowIso: String,
        newId: () -> String = { "habit-${UUID.randomUUID()}" },
    ): UpsertResult {
        val cleanPhrase = phrase.trim()
        val cleanCategory = category.trim()
        val normalizedPhrase = VoiceTextNormalize.normalize(cleanPhrase)
        if (cleanPhrase.isEmpty() || cleanCategory.isEmpty() || normalizedPhrase.isEmpty()) {
            return UpsertResult(mappings, changed = false, upserted = null)
        }
        if (isGenericPhrase(normalizedPhrase)) {
            return UpsertResult(mappings, changed = false, upserted = null)
        }
        val existingIndex = mappings.indexOfFirst { it.normalizedPhrase == normalizedPhrase }
        if (existingIndex < 0) {
            val created =
                VoiceHabitRef(
                    id = newId(),
                    phrase = cleanPhrase,
                    normalizedPhrase = normalizedPhrase,
                    category = cleanCategory,
                )
            return UpsertResult(mappings + created, changed = true, upserted = created)
        }
        val prev = mappings[existingIndex]
        val updated =
            prev.copy(
                phrase = cleanPhrase,
                normalizedPhrase = normalizedPhrase,
                category = cleanCategory,
            )
        val next = mappings.toMutableList()
        next[existingIndex] = updated
        return UpsertResult(next, changed = true, upserted = updated)
    }

    /** Learn only after confirmed save; skip if explicit category source or empty. */
    fun shouldOfferLearn(
        categorySource: String,
        habitCandidate: String,
        habitMatch: VoiceHabitMatchInfo?,
        finalCategory: String,
    ): LearnOffer? {
        if (finalCategory.isBlank()) return null
        if (categorySource == "explicit") return null
        if (habitMatch != null) {
            if (habitMatch.category != finalCategory) {
                return LearnOffer(
                    mode = "update",
                    phrase = habitMatch.phrase,
                    category = finalCategory,
                    existingId = habitMatch.id,
                )
            }
            return null
        }
        if (categorySource == "none" && habitCandidate.isNotBlank() && !isGenericPhrase(habitCandidate)) {
            return LearnOffer(
                mode = "create",
                phrase = habitCandidate,
                category = finalCategory,
                existingId = "",
            )
        }
        return null
    }

    data class LearnOffer(
        val mode: String,
        val phrase: String,
        val category: String,
        val existingId: String,
    )
}
