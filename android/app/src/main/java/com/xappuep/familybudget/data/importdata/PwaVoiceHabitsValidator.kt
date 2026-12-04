package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.voice.VoiceHabitEntity
import com.xappuep.familybudget.data.voice.VoiceHabitPhraseNormalizer

sealed class VoiceHabitsParseResult {
    data object Absent : VoiceHabitsParseResult()

    data class Empty(
        val dictionaryVersion: Int,
    ) : VoiceHabitsParseResult()

    data class Present(
        val dictionaryVersion: Int,
        val habits: List<VoiceHabitEntity>,
    ) : VoiceHabitsParseResult()
}

/**
 * Strict voiceHabits validation for Android import (stricter than PWA normalizeVoiceHabitsStore).
 * Does not generate IDs or rewrite dates. null key value ≠ absent.
 */
object PwaVoiceHabitsValidator {
    const val DICTIONARY_VERSION: Int = 1

    fun classify(root: JsonNode.Obj): VoiceHabitsParseResult {
        if (!root.map.containsKey("voiceHabits")) {
            return VoiceHabitsParseResult.Absent
        }
        val node = root.map.getValue("voiceHabits")
        // null is present-but-invalid (CORRUPT), not ABSENT
        if (node is JsonNode.Null) {
            throw PwaImportException(
                messageRu = "voiceHabits: значение null недопустимо (ключ присутствует).",
                section = "voiceHabits",
            )
        }
        val obj =
            node as? JsonNode.Obj
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: ожидался объект { version, mappings }.",
                    section = "voiceHabits",
                )
        val versionNode =
            obj.map["version"] as? JsonNode.Num
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: отсутствует или неверна version.",
                    section = "voiceHabits",
                    field = "version",
                )
        val version =
            versionNode.literal.toIntOrNull()
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: version должна быть целым числом.",
                    section = "voiceHabits",
                    field = "version",
                )
        if (version != DICTIONARY_VERSION) {
            throw PwaImportException(
                messageRu = "voiceHabits: неподдерживаемая version=$version (ожидается 1).",
                section = "voiceHabits",
                field = "version",
            )
        }
        val mappingsNode =
            obj.map["mappings"] as? JsonNode.Arr
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: mappings должен быть массивом.",
                    section = "voiceHabits",
                    field = "mappings",
                )
        if (mappingsNode.items.isEmpty()) {
            return VoiceHabitsParseResult.Empty(version)
        }
        val habits = parseMappings(mappingsNode)
        return VoiceHabitsParseResult.Present(version, habits)
    }

    private fun parseMappings(arr: JsonNode.Arr): List<VoiceHabitEntity> {
        val ids = linkedSetOf<String>()
        val norms = linkedSetOf<String>()
        return arr.items.mapIndexed { index, item ->
            val o =
                item as? JsonNode.Obj
                    ?: throw PwaImportException(
                        messageRu = "voiceHabits.mappings: запись ${index + 1} должна быть объектом.",
                        section = "voiceHabits",
                        field = "mappings",
                    )
            val id = requireNonBlankString(o, "id", index)
            if (id.length > PwaImportLimits.ID_MAX) {
                throw PwaImportException(
                    messageRu = "voiceHabits: запись ${index + 1} — недопустимый id.",
                    section = "voiceHabits",
                    field = "id",
                )
            }
            if (!ids.add(id)) {
                throw PwaImportException(
                    messageRu = "voiceHabits: дубликат id в словаре.",
                    section = "voiceHabits",
                    field = "id",
                )
            }
            val phrase = requireNonBlankString(o, "phrase", index)
            val category = requireNonBlankString(o, "category", index)
            val normalizedPhrase = requireNonBlankString(o, "normalizedPhrase", index)
            val expected = VoiceHabitPhraseNormalizer.normalize(phrase)
            if (normalizedPhrase != expected) {
                throw PwaImportException(
                    messageRu =
                        "voiceHabits: запись ${index + 1} — normalizedPhrase не совпадает " +
                            "с нормализацией PWA.",
                    section = "voiceHabits",
                    field = "normalizedPhrase",
                )
            }
            if (!norms.add(normalizedPhrase)) {
                throw PwaImportException(
                    messageRu = "voiceHabits: конфликт дубликата normalizedPhrase.",
                    section = "voiceHabits",
                    field = "normalizedPhrase",
                )
            }
            val createdAt = requireIsoInstant(o, "createdAt", index)
            val updatedAt = requireIsoInstant(o, "updatedAt", index)
            VoiceHabitEntity(
                id = id,
                phrase = phrase,
                normalizedPhrase = normalizedPhrase,
                category = category,
                createdAt = createdAt,
                updatedAt = updatedAt,
                sourceIndex = index,
            )
        }
    }

    private fun requireNonBlankString(
        o: JsonNode.Obj,
        key: String,
        index: Int,
    ): String {
        val n =
            o.map[key] as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: запись ${index + 1} — поле $key обязательно (строка).",
                    section = "voiceHabits",
                    field = key,
                )
        if (n.value.trim().isEmpty()) {
            throw PwaImportException(
                messageRu = "voiceHabits: запись ${index + 1} — пустое поле $key.",
                section = "voiceHabits",
                field = key,
            )
        }
        return n.value
    }

    private fun requireIsoInstant(
        o: JsonNode.Obj,
        key: String,
        index: Int,
    ): String {
        val n =
            o.map[key] as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "voiceHabits: запись ${index + 1} — поле $key обязательно.",
                    section = "voiceHabits",
                    field = key,
                )
        val ok =
            runCatching { java.time.Instant.parse(n.value) }.isSuccess ||
                runCatching { java.time.OffsetDateTime.parse(n.value) }.isSuccess
        if (!ok) {
            throw PwaImportException(
                messageRu = "voiceHabits: запись ${index + 1} — некорректная дата $key.",
                section = "voiceHabits",
                field = key,
            )
        }
        return n.value
    }
}
