package com.xappuep.familybudget.domain.voice

import java.util.Calendar
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * Voice command parser (PWA voice-parser.js parity + Redmi ASR fixes):
 * - «350 руб 50 коп» → 35050 minor (not 35000)
 * - category wordforms via stem («зарплату» → Зарплата)
 * - transfer commands → type=transfer (never silent expense fallback)
 */
object VoiceTransactionParse {
    private val PREPOSITIONS = setOf("с", "со", "на", "от", "из")
    private val EXPENSE_MARKERS =
        listOf(
            "расход", "потратил", "потратила", "потратили", "заплатил", "заплатила",
            "оплатил", "оплатила", "купил", "купила",
        )
    private val INCOME_MARKERS =
        listOf(
            "доход", "получил", "получила", "получили", "поступило", "пришло",
            "зарплата", "подработка", "продажи",
        )
    private val TRANSFER_MARKERS =
        listOf("перевёл", "перевел", "перевела", "перевели", "перевести", "перевод", "переводом")

    private val RUB_UNITS =
        setOf("рублей", "рубля", "руб", "р", "₽")
    private val KOP_UNITS =
        setOf("копеек", "копейки", "копейка", "коп")

    private val CATEGORY_ALIASES =
        mapOf(
            "еда" to "Продукты",
            "продукт" to "Продукты",
            "продукты" to "Продукты",
            "коммуналка" to "Коммунальные услуги",
            "такси" to "Транспорт",
            "аптека" to "Здоровье",
            "учеба" to "Образование",
            "кредит" to "Кредиты",
            "кредиты" to "Кредиты",
            "зарплата" to "Зарплата",
            "подработка" to "Подработка",
            "продажи" to "Продажи",
            "подарки" to "Подарки",
            "транспорт" to "Транспорт",
            "жилье" to "Жильё",
            "здоровье" to "Здоровье",
            "образование" to "Образование",
            "дети" to "Дети",
            "одежда" to "Одежда",
            "развлечения" to "Развлечения",
            "путешествия" to "Путешествия",
            "другое" to "Другое",
        )

    private val UNITS =
        mapOf(
            "ноль" to 0, "один" to 1, "одна" to 1, "одно" to 1, "два" to 2, "две" to 2,
            "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6, "семь" to 7,
            "восемь" to 8, "девять" to 9,
        )
    private val TEENS =
        mapOf(
            "десять" to 10, "одиннадцать" to 11, "двенадцать" to 12, "тринадцать" to 13,
            "четырнадцать" to 14, "пятнадцать" to 15, "шестнадцать" to 16,
            "семнадцать" to 17, "восемнадцать" to 18, "девятнадцать" to 19,
        )
    private val TENS =
        mapOf(
            "двадцать" to 20, "тридцать" to 30, "сорок" to 40, "пятьдесят" to 50,
            "шестьдесят" to 60, "семьдесят" to 70, "восемьдесят" to 80, "девяносто" to 90,
        )
    private val HUNDREDS =
        mapOf(
            "сто" to 100, "двести" to 200, "триста" to 300, "четыреста" to 400,
            "пятьсот" to 500, "шестьсот" to 600, "семьсот" to 700, "восемьсот" to 800,
            "девятьсот" to 900,
        )

    fun parse(
        text: String?,
        context: VoiceParseContext,
    ): VoiceParseResult {
        val transcript = (text ?: "").trim()
        val normalized = VoiceTextNormalize.normalize(transcript)
        val today = context.today.ifBlank { "1970-01-01" }
        val accounts = context.accounts
        val preferred = context.preferredAccountId
        val categories = context.categories
        val habits = context.habits
        val warnings = mutableListOf<String>()

        val isTransferCmd = TRANSFER_MARKERS.any { normalized.contains(it) }
        val amountInfo = extractAmountMinor(normalized)
        val commentInfo = extractComment(normalized)
        val dateInfo = extractDate(normalized, today)

        var category = ""
        var categorySource = "none"
        var habitMatch: VoiceHabitMatchInfo? = null
        var habitCandidate = ""
        var accountId = ""
        var fromId = ""
        var toId = ""
        var type = "expense"
        var typeRecognized = false
        var accountRecognized = false
        var transferAccountsOk = false

        if (isTransferCmd) {
            type = "transfer"
            typeRecognized = true
            val transfer = extractTransferAccounts(normalized, accounts)
            fromId = transfer.fromId
            toId = transfer.toId
            transferAccountsOk = transfer.recognized
            accountRecognized = transfer.recognized
            if (!transfer.recognized) {
                warnings.add(
                    transfer.warning.ifBlank {
                        "Направление перевода неясно — укажите счета вручную."
                    },
                )
            }
            // Do NOT classify as expense/income.
        } else {
            val explicitCategory = extractCategory(normalized, categories)
            if (explicitCategory.first) {
                category = explicitCategory.second
                categorySource = "explicit"
            } else {
                val matched = VoiceHabitLogic.findMatch(habits, normalized)
                if (matched != null && matched.category.isNotBlank()) {
                    category = matched.category
                    categorySource = "habit"
                    habitMatch =
                        VoiceHabitMatchInfo(
                            phrase = matched.phrase,
                            category = matched.category,
                            id = matched.id,
                        )
                }
            }
            if (categorySource == "none") {
                val accountHit = extractAccount(normalized, accounts, preferred)
                val accountName =
                    accounts.firstOrNull { it.id == accountHit.accountId }?.name.orEmpty()
                habitCandidate =
                    VoiceHabitLogic.extractCandidate(
                        normalized,
                        listOf(
                            amountInfo.matchedText,
                            commentInfo.matchedText,
                            dateInfo.matchedText,
                            accountName,
                        ) + EXPENSE_MARKERS + INCOME_MARKERS + TRANSFER_MARKERS,
                    )
            }
            val accountHit = extractAccount(normalized, accounts, preferred)
            accountId = accountHit.accountId
            accountRecognized = accountHit.recognized && !accountHit.ambiguous
            if (accountHit.ambiguous) {
                warnings.add("Не удалось однозначно определить счёт.")
            } else if (!accountHit.recognized) {
                val preferredAcc =
                    accounts.firstOrNull { it.id == accountHit.accountId }
                        ?: accounts.firstOrNull { it.id == preferred }
                        ?: accounts.firstOrNull()
                warnings.add(
                    "Счёт не распознан — выбран последний использованный: " +
                        (preferredAcc?.name ?: "последний использованный") + ".",
                )
            }
            val typeInfo = extractType(normalized, category, categories)
            type = typeInfo.first
            typeRecognized = typeInfo.second
            if (!typeRecognized) warnings.add("Тип операции не распознан — выбран расход.")
            if (categorySource == "none") {
                warnings.add("Категория не распознана — выберите её вручную.")
            }
        }

        if (amountInfo.amountMinor == null) {
            warnings.add("Не удалось определить сумму.")
        }

        return VoiceParseResult(
            transcript = transcript,
            type = type,
            amountMinor = amountInfo.amountMinor,
            category = category,
            accountId = accountId,
            fromAccountId = fromId,
            toAccountId = toId,
            date = dateInfo.date,
            comment = commentInfo.comment,
            categorySource = categorySource,
            habitMatch = habitMatch,
            habitCandidate = habitCandidate,
            recognized =
                VoiceRecognizedFlags(
                    type = typeRecognized,
                    amount = amountInfo.amountMinor != null,
                    category = categorySource != "none",
                    account = accountRecognized,
                    date = dateInfo.recognized,
                    comment = commentInfo.comment.isNotBlank(),
                    transferAccounts = transferAccountsOk,
                ),
            warnings = warnings,
        )
    }

    fun amountToFormString(amountMinor: Long?): String {
        if (amountMinor == null || amountMinor <= 0L) return ""
        val rub = amountMinor / 100L
        val kop = (amountMinor % 100L).toInt()
        return buildString {
            append(rub)
            append(',')
            append(kop.toString().padStart(2, '0'))
        }
    }

    /** @deprecated use amountToFormString(Long?) */
    fun amountToFormString(amount: Double?): String {
        if (amount == null || !amount.isFinite() || amount <= 0.0) return ""
        return amountToFormString(Math.round(amount * 100.0))
    }

    internal data class AmountHit(
        val amountMinor: Long?,
        val matchedText: String,
    )

    internal data class CommentHit(
        val comment: String,
        val matchedText: String,
    )

    internal data class DateHit(
        val date: String,
        val recognized: Boolean,
        val matchedText: String,
    )

    internal data class AccountHit(
        val accountId: String,
        val recognized: Boolean,
        val ambiguous: Boolean,
    )

    internal data class TransferHit(
        val fromId: String,
        val toId: String,
        val recognized: Boolean,
        val warning: String = "",
    )

    internal fun parseRussianNumberWords(tokens: List<String>): Int? {
        if (tokens.isEmpty()) return null
        var total = 0
        var current = 0
        var matched = false
        for (token in tokens) {
            when {
                UNITS.containsKey(token) -> {
                    current += UNITS.getValue(token)
                    matched = true
                }
                TEENS.containsKey(token) -> {
                    current += TEENS.getValue(token)
                    matched = true
                }
                TENS.containsKey(token) -> {
                    current += TENS.getValue(token)
                    matched = true
                }
                HUNDREDS.containsKey(token) -> {
                    current += HUNDREDS.getValue(token)
                    matched = true
                }
                token == "тысяча" || token == "тысячи" || token == "тысяч" -> {
                    if (current == 0) current = 1
                    total += current * 1000
                    current = 0
                    matched = true
                }
                else -> return null
            }
        }
        if (!matched) return null
        return total + current
    }

    private fun isNumberWord(token: String): Boolean =
        UNITS.containsKey(token) ||
            TEENS.containsKey(token) ||
            TENS.containsKey(token) ||
            HUNDREDS.containsKey(token) ||
            token == "тысяча" ||
            token == "тысячи" ||
            token == "тысяч"

    /**
     * Amount extraction in Long kopecks.
     * Priority: rub+kop compound → decimal currency → digit тысяч → word currency → kop-only → bare.
     */
    internal fun extractAmountMinor(normalized: String): AmountHit {
        // 1) «350 руб 50 коп» / «350 рублей 50 копеек» / words + копеек
        compoundRubKop(normalized)?.let { return it }

        // 2) «350,50 рублей» / «350.50 руб»
        val decimalCurrency =
            Pattern.compile(
                "(\\d{1,3}(?:[ ]\\d{3})+|\\d+)[.,](\\d{1,2})\\s*(?:рублей|рубля|руб|р|₽)",
            ).matcher(normalized)
        if (decimalCurrency.find()) {
            val whole = decimalCurrency.group(1)?.replace(" ", "") ?: return AmountHit(null, "")
            val frac = decimalCurrency.group(2) ?: "0"
            val minor = wholeToMinor(whole, frac)
            if (minor != null && minor > 0L) {
                return AmountHit(minor, decimalCurrency.group(0).orEmpty())
            }
        }

        // 3) «50 тысяч рублей»
        val digitThousands =
            Pattern.compile(
                "(?:^|\\s)(\\d{1,3}(?:[ ]\\d{3})+|\\d+)\\s*тысяч(?:а|и)?(?:\\s*(?:рублей|рубля|руб|р|₽))?",
            ).matcher(normalized)
        if (digitThousands.find()) {
            val whole = digitThousands.group(1)?.replace(" ", "") ?: return AmountHit(null, "")
            val rub = whole.toLongOrNull() ?: return AmountHit(null, "")
            val minor = rub * 1000L * 100L
            if (minor > 0L) {
                return AmountHit(minor, digitThousands.group(0)?.trim().orEmpty())
            }
        }

        // 4) integer «350 рублей» / word rubles
        val intCurrency =
            Pattern.compile(
                "(\\d{1,3}(?:[ ]\\d{3})+|\\d+)\\s*(?:рублей|рубля|руб|р|₽)(?!\\s*\\d)",
            ).matcher(normalized)
        if (intCurrency.find()) {
            val whole = intCurrency.group(1)?.replace(" ", "") ?: return AmountHit(null, "")
            val rub = whole.toLongOrNull()
            if (rub != null && rub > 0L) {
                return AmountHit(rub * 100L, intCurrency.group(0).orEmpty())
            }
        }

        val tokens = VoiceTextNormalize.tokenize(normalized)
        val currencyIndex = tokens.indexOfFirst { it in RUB_UNITS }
        if (currencyIndex > 0) {
            var start = currencyIndex - 1
            while (start >= 0 && (isNumberWord(tokens[start]) || tokens[start].all { it.isDigit() })) {
                start -= 1
            }
            val numberTokens = tokens.subList(start + 1, currencyIndex)
            val mixed = parseMixedNumberTokens(numberTokens)
            if (mixed != null && mixed > 0) {
                // Check trailing коп after rub unit
                val after = tokens.drop(currencyIndex + 1)
                val kop = parseTrailingKop(after)
                val minor = mixed.toLong() * 100L + (kop ?: 0L)
                val matched =
                    (numberTokens + tokens[currencyIndex] + if (kop != null) after.take(2) else emptyList())
                        .joinToString(" ")
                return AmountHit(minor, matched)
            }
        }

        // 5) «50 копеек» alone
        kopOnly(normalized)?.let { return it }

        // 6) bare digit / decimal
        val bare =
            Pattern.compile("(?:^|\\s)(\\d{1,3}(?:[ ]\\d{3})+|\\d+)(?:[.,](\\d{1,2}))?(?=\\s|$)")
                .matcher(normalized)
        if (bare.find()) {
            val whole = bare.group(1)?.replace(" ", "") ?: return AmountHit(null, "")
            val frac = bare.group(2)
            val minor =
                if (frac != null) {
                    wholeToMinor(whole, frac)
                } else {
                    whole.toLongOrNull()?.times(100L)
                }
            if (minor != null && minor > 0L) {
                return AmountHit(minor, bare.group(0)?.trim().orEmpty())
            }
        }
        return AmountHit(null, "")
    }

    /** Kept for tests that still call extractAmount — wraps minor as Double rubles. */
    internal fun extractAmount(normalized: String): AmountHitDouble {
        val hit = extractAmountMinor(normalized)
        return AmountHitDouble(
            amount = hit.amountMinor?.let { it / 100.0 },
            matchedText = hit.matchedText,
        )
    }

    internal data class AmountHitDouble(
        val amount: Double?,
        val matchedText: String,
    )

    private fun wholeToMinor(
        whole: String,
        fracRaw: String,
    ): Long? {
        val rub = whole.toLongOrNull() ?: return null
        val frac = fracRaw.padEnd(2, '0').take(2)
        val kop = frac.toIntOrNull() ?: return null
        if (kop !in 0..99) return null
        return rub * 100L + kop
    }

    private fun compoundRubKop(normalized: String): AmountHit? {
        // digits: 350 руб 50 коп
        val digit =
            Pattern.compile(
                "(\\d{1,3}(?:[ ]\\d{3})+|\\d+)\\s*(?:рублей|рубля|руб|р|₽)\\s+" +
                    "(\\d{1,2})\\s*(?:копеек|копейки|копейка|коп)",
            ).matcher(normalized)
        if (digit.find()) {
            val whole = digit.group(1)?.replace(" ", "") ?: return null
            val kopRaw = digit.group(2) ?: return null
            val minor = wholeToMinor(whole, kopRaw.padStart(2, '0'))
            if (minor != null && minor > 0L) {
                return AmountHit(minor, digit.group(0).orEmpty())
            }
        }

        // words: триста пятьдесят рублей пятьдесят копеек
        val tokens = VoiceTextNormalize.tokenize(normalized)
        val rubIdx = tokens.indexOfFirst { it in RUB_UNITS }
        if (rubIdx > 0) {
            var start = rubIdx - 1
            while (start >= 0 && (isNumberWord(tokens[start]) || tokens[start].all { it.isDigit() })) {
                start -= 1
            }
            val rubTokens = tokens.subList(start + 1, rubIdx)
            val rubValue = parseMixedNumberTokens(rubTokens) ?: return null
            if (rubValue <= 0) return null
            val after = tokens.drop(rubIdx + 1)
            val kop = parseTrailingKop(after) ?: return null
            val matched =
                (rubTokens + tokens[rubIdx] + after.takeWhileIndexed { i, t ->
                    i == 0 || isNumberWord(t) || t.all { ch -> ch.isDigit() } || t in KOP_UNITS
                }.take(4)).joinToString(" ")
            return AmountHit(rubValue.toLong() * 100L + kop, matched)
        }
        return null
    }

    private fun parseTrailingKop(after: List<String>): Long? {
        if (after.isEmpty()) return null
        // «50 коп» or «пятьдесят копеек»
        val kopUnitIdx = after.indexOfFirst { it in KOP_UNITS }
        if (kopUnitIdx <= 0) return null
        val kopTokens = after.subList(0, kopUnitIdx)
        if (kopTokens.size == 1 && kopTokens[0].all { it.isDigit() }) {
            val k = kopTokens[0].toIntOrNull() ?: return null
            if (k !in 0..99) return null
            return k.toLong()
        }
        val words = parseRussianNumberWords(kopTokens) ?: return null
        if (words !in 0..99) return null
        return words.toLong()
    }

    private fun kopOnly(normalized: String): AmountHit? {
        val digit =
            Pattern.compile(
                "(?:^|\\s)(\\d{1,2})\\s*(?:копеек|копейки|копейка|коп)(?:\\s|$)",
            ).matcher(normalized)
        if (digit.find()) {
            val k = digit.group(1)?.toIntOrNull() ?: return null
            if (k !in 1..99) return null
            return AmountHit(k.toLong(), digit.group(0)?.trim().orEmpty())
        }
        val tokens = VoiceTextNormalize.tokenize(normalized)
        val kopIdx = tokens.indexOfFirst { it in KOP_UNITS }
        if (kopIdx > 0) {
            var start = kopIdx - 1
            while (start >= 0 && isNumberWord(tokens[start])) start -= 1
            val words = parseRussianNumberWords(tokens.subList(start + 1, kopIdx)) ?: return null
            if (words !in 1..99) return null
            return AmountHit(
                words.toLong(),
                tokens.subList(start + 1, kopIdx + 1).joinToString(" "),
            )
        }
        return null
    }

    private fun parseMixedNumberTokens(tokens: List<String>): Int? {
        if (tokens.isEmpty()) return null
        if (tokens.all { isNumberWord(it) }) return parseRussianNumberWords(tokens)
        if (tokens.size >= 2 &&
            tokens[0].all { it.isDigit() } &&
            (tokens[1] == "тысяч" || tokens[1] == "тысячи" || tokens[1] == "тысяча")
        ) {
            val base = tokens[0].toIntOrNull() ?: return null
            val rest = parseRussianNumberWords(tokens.drop(2)) ?: 0
            return base * 1000 + rest
        }
        if (tokens.size == 1 && tokens[0].all { it.isDigit() }) {
            return tokens[0].toIntOrNull()
        }
        return parseRussianNumberWords(tokens.filter { isNumberWord(it) })
    }

    private fun extractComment(normalized: String): CommentHit {
        val m =
            Pattern.compile("(?:^|\\s)(?:комментарий|примечание)\\s+(.+)$")
                .matcher(normalized)
        if (!m.find()) return CommentHit("", "")
        return CommentHit(m.group(1)?.trim().orEmpty(), m.group(0)?.trim().orEmpty())
    }

    internal fun addDaysToDateString(
        dateString: String,
        days: Int,
    ): String {
        val parts = dateString.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return dateString
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(parts[0], parts[1] - 1, parts[2])
        cal.add(Calendar.DAY_OF_MONTH, days)
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun extractDate(
        normalized: String,
        today: String,
    ): DateHit {
        if (Regex("""(?:^|\s)позавчера(?:\s|$)""").containsMatchIn(normalized)) {
            return DateHit(addDaysToDateString(today, -2), true, "позавчера")
        }
        if (Regex("""(?:^|\s)вчера(?:\s|$)""").containsMatchIn(normalized)) {
            return DateHit(addDaysToDateString(today, -1), true, "вчера")
        }
        if (Regex("""(?:^|\s)сегодня(?:\s|$)""").containsMatchIn(normalized)) {
            return DateHit(today, true, "сегодня")
        }
        return DateHit(today, false, "")
    }

    internal fun stemCategoryToken(token: String): String {
        val value = VoiceTextNormalize.normalize(token)
        if (value.isEmpty()) return ""
        val endings =
            listOf(
                "ами", "ями", "ого", "ему", "ому", "ыми", "ими",
                "ой", "ей", "ая", "ое", "ые", "ие", "ый", "ий",
                "ов", "ев", "ам", "ям", "ах", "ях", "ом", "ем",
                "у", "ю", "а", "я", "е", "и", "ы",
            )
        for (ending in endings) {
            // «зарплату» → keep stem length >= 4 («зарплат»)
            if (value.length - ending.length >= 4 && value.endsWith(ending)) {
                return value.dropLast(ending.length)
            }
        }
        return value
    }

    private fun categoryStemMatch(
        haystackToken: String,
        needle: String,
    ): Boolean {
        val h = stemCategoryToken(haystackToken)
        val n = stemCategoryToken(needle)
        if (h.isEmpty() || n.isEmpty()) return false
        if (h == n) return true
        // prefix for short aliases like «продукт» vs «продукты»
        if (h.length >= 4 && n.length >= 4 && (h.startsWith(n) || n.startsWith(h))) return true
        return false
    }

    private fun extractCategory(
        normalized: String,
        categories: VoiceCategories,
    ): Pair<Boolean, String> {
        val tokens = VoiceTextNormalize.tokenize(normalized)
        val candidates =
            (categories.expense + categories.income).toSet().sortedByDescending { it.length }

        // Exact / substring of full category name (Жильё, Коммунальные услуги)
        for (category in candidates) {
            val needle = VoiceTextNormalize.normalize(category)
            if (needle.isNotEmpty() && normalized.contains(needle)) {
                return true to category
            }
        }

        // Stem match against category names (зарплату ↔ Зарплата)
        for (category in candidates) {
            val needle = VoiceTextNormalize.normalize(category)
            if (needle.isEmpty()) continue
            if (tokens.any { categoryStemMatch(it, needle) }) {
                return true to category
            }
            // multi-word category: match last significant token
            val needleTokens = VoiceTextNormalize.tokenize(needle).filter { it !in PREPOSITIONS }
            if (needleTokens.isNotEmpty() &&
                needleTokens.all { nt -> tokens.any { categoryStemMatch(it, nt) } }
            ) {
                return true to category
            }
        }

        // Aliases with stem
        for (token in tokens) {
            val direct = CATEGORY_ALIASES[token]
            if (direct != null) return true to direct
            val stemmed = stemCategoryToken(token)
            for ((alias, category) in CATEGORY_ALIASES) {
                if (categoryStemMatch(token, alias) || stemmed == stemCategoryToken(alias)) {
                    return true to category
                }
            }
        }

        for ((alias, category) in CATEGORY_ALIASES) {
            if (alias.length >= 4 && normalized.contains(alias)) {
                return true to category
            }
        }
        return false to ""
    }

    private fun stem(token: String): String {
        val value = VoiceTextNormalize.normalize(token)
        if (value.isEmpty()) return ""
        if (value.startsWith("счет")) return "счет"
        if (value.startsWith("карт")) return "карт"
        if (value.startsWith("кошел")) return "кошел"
        if (value.startsWith("наличн")) return "наличн"
        return stemCategoryToken(value)
    }

    private fun tokensMatch(
        accountToken: String,
        speechToken: String,
    ): Boolean {
        val left = VoiceTextNormalize.normalize(accountToken)
        val right = VoiceTextNormalize.normalize(speechToken)
        if (left.isEmpty() || right.isEmpty()) return false
        if (left == right) return true
        val leftStem = stem(left)
        val rightStem = stem(right)
        if (leftStem.isNotEmpty() && leftStem == rightStem && leftStem.length >= 4) return true
        if (left.length < 4 || right.length < 4) return false
        val prefixLength = minOf(left.length, right.length, 6)
        return left.take(prefixLength) == right.take(prefixLength) ||
            left.startsWith(right.take(4)) ||
            right.startsWith(left.take(4))
    }

    private fun isAccountTypeToken(token: String): Boolean {
        val value = VoiceTextNormalize.normalize(token)
        return value.startsWith("счет") ||
            value.startsWith("карт") ||
            value.startsWith("кошел") ||
            value.startsWith("наличн")
    }

    private fun scoreAccount(
        speechTokens: List<String>,
        account: VoiceAccountRef,
    ): Int {
        val accountTokens =
            VoiceTextNormalize.tokenize(VoiceTextNormalize.normalize(account.name))
                .filter { it !in PREPOSITIONS && it.length > 1 }
        if (accountTokens.isEmpty() || speechTokens.isEmpty()) return 0
        var score = 0
        var matchedAccountTokens = 0
        for (accountToken in accountTokens) {
            if (speechTokens.any { tokensMatch(accountToken, it) }) {
                matchedAccountTokens += 1
                score += if (isAccountTypeToken(accountToken)) 1 else 3
            }
        }
        if (score == 0) return 0
        // Prefer names fully covered by speech («Карта» over «Тестовая карта» for «карты»).
        if (matchedAccountTokens == accountTokens.size) {
            score += 5
        }
        // Exact / stem-equal short name bonus
        if (accountTokens.size == 1 && speechTokens.size == 1 &&
            tokensMatch(accountTokens[0], speechTokens[0])
        ) {
            score += 4
        }
        // Alias: «наличные» / «наличными» ↔ account containing «налич»
        if (speechTokens.any { stem(it).startsWith("наличн") } &&
            accountTokens.any { stem(it).startsWith("наличн") || it.startsWith("налич") }
        ) {
            score += 3
        }
        return score
    }

    private fun extractAccount(
        normalized: String,
        accounts: List<VoiceAccountRef>,
        preferredAccountId: String,
    ): AccountHit {
        if (accounts.isEmpty()) {
            return AccountHit(preferredAccountId, recognized = false, ambiguous = false)
        }
        val speechTokens =
            VoiceTextNormalize.tokenize(normalized)
                .filter { it !in PREPOSITIONS && it.length > 1 }
        val scored =
            accounts
                .map { it to scoreAccount(speechTokens, it) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
        if (scored.isEmpty()) {
            return AccountHit(
                preferredAccountId.ifBlank { accounts[0].id },
                recognized = false,
                ambiguous = false,
            )
        }
        val best = scored[0]
        val tied = scored.filter { it.second == best.second }
        if (tied.size > 1) {
            return AccountHit(
                preferredAccountId.ifBlank { best.first.id },
                recognized = false,
                ambiguous = true,
            )
        }
        return AccountHit(best.first.id, recognized = true, ambiguous = false)
    }

    /**
     * «перевёл 500 руб с карты на наличные»
     */
    internal fun extractTransferAccounts(
        normalized: String,
        accounts: List<VoiceAccountRef>,
    ): TransferHit {
        if (accounts.size < 2) {
            return TransferHit("", "", false, "Для перевода нужны минимум два счёта.")
        }
        val tokens = VoiceTextNormalize.tokenize(normalized)
        fun segmentAfter(preps: Set<String>): List<String> {
            val idx = tokens.indexOfFirst { it in preps }
            if (idx < 0 || idx >= tokens.lastIndex) return emptyList()
            return tokens.drop(idx + 1).takeWhile { t ->
                t !in setOf("с", "со", "на", "от", "из") &&
                    t !in RUB_UNITS &&
                    t !in KOP_UNITS &&
                    t !in TRANSFER_MARKERS &&
                    !t.all { ch -> ch.isDigit() } &&
                    !isNumberWord(t)
            }
        }
        // Prefer «с …» then «на …»
        val fromSeg = segmentAfter(setOf("с", "со"))
        val toSeg = segmentAfter(setOf("на"))
        // Also «наличными» without «на»
        val toTokens =
            if (toSeg.isNotEmpty()) {
                toSeg
            } else {
                tokens.filter {
                    stem(it).startsWith("наличн") || it == "наличные" || it == "наличными"
                }
            }

        fun bestAccount(seg: List<String>): Pair<VoiceAccountRef?, Boolean> {
            if (seg.isEmpty()) return null to false
            val scored =
                accounts
                    .map { it to scoreAccount(seg, it) }
                    .filter { it.second > 0 }
                    .sortedByDescending { it.second }
            if (scored.isEmpty()) return null to false
            val best = scored[0]
            val tied = scored.count { it.second == best.second }
            return best.first to (tied == 1)
        }

        val (fromAcc, fromOk) = bestAccount(fromSeg)
        val (toAcc, toOk) = bestAccount(toTokens)

        if (fromAcc != null && toAcc != null && fromAcc.id != toAcc.id && fromOk && toOk) {
            return TransferHit(fromAcc.id, toAcc.id, recognized = true)
        }
        if (fromAcc != null && toAcc != null && fromAcc.id == toAcc.id) {
            return TransferHit(
                fromAcc.id,
                "",
                false,
                "Счета перевода совпадают — уточните вручную.",
            )
        }
        return TransferHit(
            fromId = fromAcc?.id.orEmpty(),
            toId = toAcc?.id.orEmpty(),
            recognized = false,
            warning = "Направление перевода неясно — укажите счета вручную.",
        )
    }

    private fun extractType(
        normalized: String,
        category: String,
        categories: VoiceCategories,
    ): Pair<String, Boolean> {
        // Transfer markers handled earlier — never treat as expense here if present.
        if (TRANSFER_MARKERS.any { normalized.contains(it) }) {
            return "transfer" to true
        }
        val hasExpense = EXPENSE_MARKERS.any { normalized.contains(it) }
        val hasIncome = INCOME_MARKERS.any { normalized.contains(it) }
        if (hasIncome && !hasExpense) return "income" to true
        if (hasExpense && !hasIncome) return "expense" to true
        if (hasIncome && hasExpense) return "expense" to false
        val inExpense = category.isNotEmpty() && categories.expense.contains(category)
        val inIncome = category.isNotEmpty() && categories.income.contains(category)
        if (inExpense && !inIncome) return "expense" to true
        if (inIncome && !inExpense) return "income" to true
        return "expense" to false
    }

    private inline fun <T> List<T>.takeWhileIndexed(predicate: (index: Int, T) -> Boolean): List<T> {
        val out = ArrayList<T>()
        for ((i, item) in this.withIndex()) {
            if (!predicate(i, item)) break
            out.add(item)
        }
        return out
    }
}
