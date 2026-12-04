package com.xappuep.familybudget.data.importdata

/**
 * Strict JSON tree with duplicate-key rejection. Pure Kotlin (unit-testable, no android.util).
 */
sealed class JsonNode {
    data class Obj(val map: Map<String, JsonNode>) : JsonNode()

    data class Arr(val items: List<JsonNode>) : JsonNode()

    data class Str(val value: String) : JsonNode()

    data class Num(val literal: String) : JsonNode()

    data class Bool(val value: Boolean) : JsonNode()

    data object Null : JsonNode()
}

object PwaStrictJson {
    fun parseUtf8(bytes: ByteArray): JsonNode {
        if (bytes.size > PwaImportLimits.MAX_BYTES) {
            throw PwaImportException(
                messageRu = "Файл слишком большой. Максимальный размер — 5 МБ.",
                section = "file",
                field = "size",
            )
        }
        val text =
            try {
                String(bytes, Charsets.UTF_8)
            } catch (t: Throwable) {
                throw PwaImportException(
                    messageRu = "Не удалось прочитать файл как UTF-8.",
                    section = "file",
                    field = "encoding",
                    cause = t,
                )
            }
        return parseText(text)
    }

    fun parseText(text: String): JsonNode {
        if (text.toByteArray(Charsets.UTF_8).size > PwaImportLimits.MAX_BYTES) {
            throw PwaImportException(
                messageRu = "Файл слишком большой. Максимальный размер — 5 МБ.",
                section = "file",
                field = "size",
            )
        }
        return try {
            Parser(text).parseRoot()
        } catch (e: PwaImportException) {
            throw e
        } catch (t: Throwable) {
            throw PwaImportException(
                messageRu = "Некорректный JSON: файл отклонён.",
                section = "json",
                cause = t,
            )
        }
    }

    private class Parser(
        private val s: String,
    ) {
        private var i = 0

        fun parseRoot(): JsonNode {
            skipWs()
            val v = parseValue()
            skipWs()
            if (i < s.length) {
                throw PwaImportException(
                    messageRu = "После корня JSON обнаружены лишние данные.",
                    section = "json",
                )
            }
            return v
        }

        private fun parseValue(): JsonNode {
            skipWs()
            if (i >= s.length) fail()
            return when (s[i]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonNode.Str(parseString())
                't' -> parseLiteral("true", JsonNode.Bool(true))
                'f' -> parseLiteral("false", JsonNode.Bool(false))
                'n' -> parseLiteral("null", JsonNode.Null)
                else -> {
                    if (s[i] == '-' || s[i] in '0'..'9') {
                        JsonNode.Num(parseNumberLiteral())
                    } else {
                        fail()
                    }
                }
            }
        }

        private fun parseObject(): JsonNode.Obj {
            expect('{')
            skipWs()
            val map = linkedMapOf<String, JsonNode>()
            if (peek('}')) {
                i++
                return JsonNode.Obj(map)
            }
            while (true) {
                skipWs()
                if (s.getOrNull(i) != '"') fail()
                val key = parseString()
                if (map.containsKey(key)) {
                    throw PwaImportException(
                        messageRu = "Некорректный JSON: повторяющийся ключ «$key».",
                        section = "json",
                        field = key,
                    )
                }
                skipWs()
                expect(':')
                map[key] = parseValue()
                skipWs()
                when {
                    peek(',') -> {
                        i++
                        continue
                    }
                    peek('}') -> {
                        i++
                        break
                    }
                    else -> fail()
                }
            }
            return JsonNode.Obj(map)
        }

        private fun parseArray(): JsonNode.Arr {
            expect('[')
            skipWs()
            val items = mutableListOf<JsonNode>()
            if (peek(']')) {
                i++
                return JsonNode.Arr(items)
            }
            while (true) {
                items += parseValue()
                skipWs()
                when {
                    peek(',') -> {
                        i++
                        continue
                    }
                    peek(']') -> {
                        i++
                        break
                    }
                    else -> fail()
                }
            }
            return JsonNode.Arr(items)
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) fail()
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) fail()
                                val hex = s.substring(i, i + 4)
                                i += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> fail()
                        }
                    }
                    else -> sb.append(c)
                }
            }
            fail()
        }

        private fun parseNumberLiteral(): String {
            val start = i
            if (peek('-')) i++
            if (peek('0')) {
                i++
            } else {
                if (i >= s.length || s[i] !in '1'..'9') fail()
                while (i < s.length && s[i] in '0'..'9') i++
            }
            if (peek('.')) {
                i++
                if (i >= s.length || s[i] !in '0'..'9') fail()
                while (i < s.length && s[i] in '0'..'9') i++
            }
            if (peek('e') || peek('E')) {
                i++
                if (peek('+') || peek('-')) i++
                if (i >= s.length || s[i] !in '0'..'9') fail()
                while (i < s.length && s[i] in '0'..'9') i++
            }
            return s.substring(start, i)
        }

        private fun parseLiteral(
            lit: String,
            node: JsonNode,
        ): JsonNode {
            if (!s.startsWith(lit, i)) fail()
            i += lit.length
            return node
        }

        private fun skipWs() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(c: Char): Boolean = i < s.length && s[i] == c

        private fun expect(c: Char) {
            if (!peek(c)) fail()
            i++
        }

        private fun fail(): Nothing =
            throw PwaImportException(
                messageRu = "Некорректный JSON: файл отклонён.",
                section = "json",
            )
    }
}
