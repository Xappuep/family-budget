package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Validates PWA 8.2 export (schemaVersion 2 only). No silent account fallback. No ×100.
 */
object PwaFinanceValidator {
    fun validate(root: JsonNode): ValidatedPwaFinance {
        val obj = root.asObj("корень")
        val application = obj.optionalString("application")
        val exportedAt = obj.optionalString("exportedAt")
        val formatVersion = obj.requireInt("version", "корень")
        if (formatVersion != PwaImportLimits.SCHEMA_VERSION) {
            throw PwaImportException(
                messageRu =
                    if (formatVersion == 1) {
                        "Резервная копия формата version 1 не поддерживается. " +
                            "Получите совместимую копию (version 2) из актуальной веб-версии приложения."
                    } else {
                        "Неподдерживаемая версия резервной копии: $formatVersion. Требуется 2."
                    },
                section = "version",
                field = "version",
            )
        }

        val data = obj.requireObj("data", "корень")
        val schemaVersion = data.requireInt("schemaVersion", "data")
        if (schemaVersion != PwaImportLimits.SCHEMA_VERSION) {
            throw PwaImportException(
                messageRu =
                    if (schemaVersion == 1) {
                        "data.schemaVersion 1 не поддерживается. " +
                            "Получите совместимую резервную копию (schemaVersion 2) из актуальной веб-версии."
                    } else {
                        "Неподдерживаемый data.schemaVersion=$schemaVersion. Требуется 2."
                    },
                section = "data",
                field = "schemaVersion",
            )
        }
        if (formatVersion != schemaVersion) {
            throw PwaImportException(
                messageRu = "Конфликт version ($formatVersion) и data.schemaVersion ($schemaVersion).",
                section = "version",
                field = "schemaVersion",
            )
        }

        // Strict voiceHabits: ABSENT / EMPTY / PRESENT or throw CORRUPT
        val voiceHabits = PwaVoiceHabitsValidator.classify(obj)

        val accountsNode = data.requireArr("accounts", "data")
        val transfersNode = data.requireArr("transfers", "data")
        val transactionsNode = data.requireArr("transactions", "data")
        val goalsNode = data.requireArr("goals", "data")
        val contributionsNode = data.requireArr("contributions", "data")

        if (accountsNode.items.isEmpty()) {
            throw PwaImportException(
                messageRu = "Accounts: требуется хотя бы один счёт.",
                section = "accounts",
            )
        }

        val allIds = linkedSetOf<String>()
        collectIds(accountsNode, "accounts", allIds)
        collectIds(transfersNode, "transfers", allIds)
        collectIds(transactionsNode, "transactions", allIds)
        collectIds(goalsNode, "goals", allIds)
        collectIds(contributionsNode, "contributions", allIds)

        val defaults = mutableListOf<String>()
        val accounts = parseAccounts(accountsNode)
        val accountIds = accounts.map { it.id }.toSet()
        val goals = parseGoals(goalsNode, defaults)
        val goalIds = goals.map { it.id }.toSet()
        val transactions = parseTransactions(transactionsNode, accountIds)
        val transfers = parseTransfers(transfersNode, accountIds)
        val contributions = parseContributions(contributionsNode, accountIds, goalIds)

        val moneySums =
            PwaImportMoneySums(
                openingBalancesMinor =
                    PwaMoneyParse.checkedSum(
                        accounts.map { it.openingBalanceMinor },
                        "accounts",
                        "openingBalance",
                    ),
                incomeMinor =
                    PwaMoneyParse.checkedSum(
                        transactions.filter { it.type == "income" }.map { it.amountMinor },
                        "transactions",
                        "amount(income)",
                    ),
                expenseMinor =
                    PwaMoneyParse.checkedSum(
                        transactions.filter { it.type == "expense" }.map { it.amountMinor },
                        "transactions",
                        "amount(expense)",
                    ),
                transfersMinor =
                    PwaMoneyParse.checkedSum(
                        transfers.map { it.amountMinor },
                        "transfers",
                        "amount",
                    ),
                goalTargetsMinor =
                    PwaMoneyParse.checkedSum(goals.map { it.targetMinor }, "goals", "target"),
                goalInitialMinor =
                    PwaMoneyParse.checkedSum(
                        goals.map { it.initialAmountMinor },
                        "goals",
                        "initialAmount",
                    ),
                contributionsMinor =
                    PwaMoneyParse.checkedSum(
                        contributions.map { it.amountMinor },
                        "contributions",
                        "amount",
                    ),
            )

        return ValidatedPwaFinance(
            application = application,
            exportedAt = exportedAt,
            formatVersion = formatVersion,
            schemaVersion = schemaVersion,
            accounts = accounts,
            transfers = transfers,
            transactions = transactions,
            goals = goals,
            contributions = contributions,
            voiceHabits = voiceHabits,
            defaultsApplied = defaults,
            moneySums = moneySums,
        )
    }

    private fun collectIds(
        arr: JsonNode.Arr,
        section: String,
        allIds: MutableSet<String>,
    ) {
        arr.items.forEachIndexed { index, item ->
            val obj = item.asObj("$section[${index + 1}]")
            val id = obj.requireNonBlankString("id", section, index)
            if (id.length > PwaImportLimits.ID_MAX) {
                throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — недопустимый ID.",
                    section = section,
                    field = "id",
                )
            }
            if (!allIds.add(id)) {
                throw PwaImportException(
                    messageRu = "$section: дубликат ID (глобальная уникальность нарушена).",
                    section = section,
                    field = "id",
                )
            }
        }
    }

    private fun parseAccounts(arr: JsonNode.Arr): List<AccountEntity> =
        arr.items.mapIndexed { index, item ->
            val o = item.asObj("accounts")
            val name = o.requireText("name", "accounts", index, PwaImportLimits.ACCOUNT_NAME_MAX, required = true)
            val opening =
                PwaMoneyParse.requireSafeIntegerMoney(
                    o.requireNode("openingBalance", "accounts", index),
                    "accounts",
                    "openingBalance",
                    index,
                    allowZero = true,
                    allowNegative = true,
                )
            val createdAt = o.optionalCreatedAt("accounts", index)
            AccountEntity(
                id = o.requireNonBlankString("id", "accounts", index),
                name = name.trim(),
                openingBalanceMinor = opening,
                createdAt = createdAt,
                sourceIndex = index,
            )
        }

    private fun parseTransactions(
        arr: JsonNode.Arr,
        accountIds: Set<String>,
    ): List<TransactionEntity> =
        arr.items.mapIndexed { index, item ->
            val o = item.asObj("transactions")
            val type = o.requireNonBlankString("type", "transactions", index)
            if (type != "income" && type != "expense") {
                throw PwaImportException(
                    messageRu = "Transactions: запись ${index + 1} — недопустимый type.",
                    section = "transactions",
                    field = "type",
                )
            }
            val date = o.requireDate("date", "transactions", index, allowEmpty = false)
            val amount =
                PwaMoneyParse.requireSafeIntegerMoney(
                    o.requireNode("amount", "transactions", index),
                    "transactions",
                    "amount",
                    index,
                    allowZero = false,
                    allowNegative = false,
                )
            val accountId = o.requireNonBlankString("accountId", "transactions", index)
            if (!accountIds.contains(accountId)) {
                throw PwaImportException(
                    messageRu =
                        "Transactions: запись ${index + 1} — неизвестный accountId (fallback запрещён).",
                    section = "transactions",
                    field = "accountId",
                )
            }
            TransactionEntity(
                id = o.requireNonBlankString("id", "transactions", index),
                date = date,
                type = type,
                amountMinor = amount,
                accountId = accountId,
                category =
                    o.requireText(
                        "category",
                        "transactions",
                        index,
                        PwaImportLimits.CATEGORY_MAX,
                        required = true,
                    ).trim(),
                member =
                    o.requireText(
                        "member",
                        "transactions",
                        index,
                        PwaImportLimits.MEMBER_MAX,
                        required = false,
                    ).trim(),
                comment =
                    o.requireText(
                        "comment",
                        "transactions",
                        index,
                        PwaImportLimits.TX_COMMENT_MAX,
                        required = false,
                    ).trim(),
                createdAt = o.optionalCreatedAt("transactions", index),
                sourceIndex = index,
            )
        }

    private fun parseTransfers(
        arr: JsonNode.Arr,
        accountIds: Set<String>,
    ): List<TransferEntity> =
        arr.items.mapIndexed { index, item ->
            val o = item.asObj("transfers")
            val from = o.requireNonBlankString("fromAccountId", "transfers", index)
            val to = o.requireNonBlankString("toAccountId", "transfers", index)
            if (!accountIds.contains(from) || !accountIds.contains(to) || from == to) {
                throw PwaImportException(
                    messageRu = "Transfers: запись ${index + 1} — недопустимые счета перевода.",
                    section = "transfers",
                    field = "fromAccountId/toAccountId",
                )
            }
            TransferEntity(
                id = o.requireNonBlankString("id", "transfers", index),
                date = o.requireDate("date", "transfers", index, allowEmpty = false),
                fromAccountId = from,
                toAccountId = to,
                amountMinor =
                    PwaMoneyParse.requireSafeIntegerMoney(
                        o.requireNode("amount", "transfers", index),
                        "transfers",
                        "amount",
                        index,
                        allowZero = false,
                        allowNegative = false,
                    ),
                comment =
                    o.requireText(
                        "comment",
                        "transfers",
                        index,
                        PwaImportLimits.TRANSFER_COMMENT_MAX,
                        required = false,
                    ).trim(),
                createdAt = o.optionalCreatedAt("transfers", index),
                sourceIndex = index,
            )
        }

    private fun parseGoals(
        arr: JsonNode.Arr,
        defaults: MutableList<String>,
    ): List<GoalEntity> =
        arr.items.mapIndexed { index, item ->
            val o = item.asObj("goals")
            val type = o.requireNonBlankString("type", "goals", index)
            if (type != "deposit" && type != "credit") {
                throw PwaImportException(
                    messageRu = "Goals: запись ${index + 1} — недопустимый type.",
                    section = "goals",
                    field = "type",
                )
            }
            val capitalization =
                when (val c = o.map["capitalization"]) {
                    null -> {
                        defaults += "goals[$index].capitalization=monthly"
                        "monthly"
                    }
                    is JsonNode.Str -> {
                        if (c.value != "monthly" && c.value != "none") {
                            throw PwaImportException(
                                messageRu = "Goals: запись ${index + 1} — недопустимая capitalization.",
                                section = "goals",
                                field = "capitalization",
                            )
                        }
                        c.value
                    }
                    else ->
                        throw PwaImportException(
                            messageRu = "Goals: запись ${index + 1} — capitalization должна быть строкой.",
                            section = "goals",
                            field = "capitalization",
                        )
                }
            val openedAt =
                when (val n = o.map["openedAt"]) {
                    null, JsonNode.Null -> {
                        defaults += "goals[$index].openedAt="
                        ""
                    }
                    is JsonNode.Str -> {
                        if (n.value.isNotEmpty()) requireCalendarDate(n.value, "goals", "openedAt", index)
                        n.value
                    }
                    else ->
                        throw PwaImportException(
                            messageRu = "Goals: запись ${index + 1} — некорректный openedAt.",
                            section = "goals",
                            field = "openedAt",
                        )
                }
            val balanceAsOf =
                when (val n = o.map["balanceAsOf"]) {
                    null, JsonNode.Null -> {
                        defaults += "goals[$index].balanceAsOf="
                        ""
                    }
                    is JsonNode.Str -> {
                        if (n.value.isNotEmpty()) requireCalendarDate(n.value, "goals", "balanceAsOf", index)
                        n.value
                    }
                    else ->
                        throw PwaImportException(
                            messageRu = "Goals: запись ${index + 1} — некорректный balanceAsOf.",
                            section = "goals",
                            field = "balanceAsOf",
                        )
                }
            GoalEntity(
                id = o.requireNonBlankString("id", "goals", index),
                type = type,
                name =
                    o.requireText("name", "goals", index, PwaImportLimits.GOAL_NAME_MAX, required = true)
                        .trim(),
                targetMinor =
                    PwaMoneyParse.requireSafeIntegerMoney(
                        o.requireNode("target", "goals", index),
                        "goals",
                        "target",
                        index,
                        allowZero = false,
                        allowNegative = false,
                    ),
                initialAmountMinor =
                    PwaMoneyParse.requireSafeIntegerMoney(
                        o.requireNode("initialAmount", "goals", index),
                        "goals",
                        "initialAmount",
                        index,
                        allowZero = true,
                        allowNegative = false,
                    ),
                deadline = o.requireDate("deadline", "goals", index, allowEmpty = true),
                comment =
                    o.requireText(
                        "comment",
                        "goals",
                        index,
                        PwaImportLimits.GOAL_COMMENT_MAX,
                        required = false,
                    ).trim(),
                openedAt = openedAt,
                balanceAsOf = balanceAsOf,
                capitalization = capitalization,
                annualRate =
                    PwaMoneyParse.requireFiniteAnnualRate(
                        o.requireNode("annualRate", "goals", index),
                        "goals",
                        "annualRate",
                        index,
                    ),
                createdAt = o.optionalCreatedAt("goals", index),
                sourceIndex = index,
            )
        }

    private fun parseContributions(
        arr: JsonNode.Arr,
        accountIds: Set<String>,
        goalIds: Set<String>,
    ): List<ContributionEntity> =
        arr.items.mapIndexed { index, item ->
            val o = item.asObj("contributions")
            val goalId = o.requireNonBlankString("goalId", "contributions", index)
            if (!goalIds.contains(goalId)) {
                throw PwaImportException(
                    messageRu = "Contributions: запись ${index + 1} — неизвестный goalId.",
                    section = "contributions",
                    field = "goalId",
                )
            }
            val accountId = o.requireNonBlankString("accountId", "contributions", index)
            if (!accountIds.contains(accountId)) {
                throw PwaImportException(
                    messageRu =
                        "Contributions: запись ${index + 1} — неизвестный accountId (fallback запрещён).",
                    section = "contributions",
                    field = "accountId",
                )
            }
            ContributionEntity(
                id = o.requireNonBlankString("id", "contributions", index),
                goalId = goalId,
                accountId = accountId,
                date = o.requireDate("date", "contributions", index, allowEmpty = false),
                amountMinor =
                    PwaMoneyParse.requireSafeIntegerMoney(
                        o.requireNode("amount", "contributions", index),
                        "contributions",
                        "amount",
                        index,
                        allowZero = false,
                        allowNegative = false,
                    ),
                source =
                    o.requireText(
                        "source",
                        "contributions",
                        index,
                        PwaImportLimits.CONTRIB_SOURCE_MAX,
                        required = false,
                    ).trim(),
                comment =
                    o.requireText(
                        "comment",
                        "contributions",
                        index,
                        PwaImportLimits.CONTRIB_COMMENT_MAX,
                        required = false,
                    ).trim(),
                createdAt = o.optionalCreatedAt("contributions", index),
                sourceIndex = index,
            )
        }

    private fun requireCalendarDate(
        value: String,
        section: String,
        field: String,
        index: Int,
    ) {
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(value)) {
            throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — некорректная дата ($field).",
                section = section,
                field = field,
            )
        }
        try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — календарно неверная дата ($field).",
                section = section,
                field = field,
            )
        }
    }

    private fun JsonNode.asObj(label: String): JsonNode.Obj =
        this as? JsonNode.Obj
            ?: throw PwaImportException(
                messageRu = "Ожидался объект JSON ($label).",
                section = label,
            )

    private fun JsonNode.Obj.requireObj(
        key: String,
        section: String,
    ): JsonNode.Obj =
        map[key] as? JsonNode.Obj
            ?: throw PwaImportException(
                messageRu = "$section: отсутствует объект «$key».",
                section = section,
                field = key,
            )

    private fun JsonNode.Obj.requireArr(
        key: String,
        section: String,
    ): JsonNode.Arr =
        map[key] as? JsonNode.Arr
            ?: throw PwaImportException(
                messageRu = "$section: отсутствует массив «$key».",
                section = section,
                field = key,
            )

    private fun JsonNode.Obj.requireInt(
        key: String,
        section: String,
    ): Int {
        val n =
            map[key] as? JsonNode.Num
                ?: throw PwaImportException(
                    messageRu = "$section: поле «$key» должно быть целым числом.",
                    section = section,
                    field = key,
                )
        return n.literal.toIntOrNull()
            ?: throw PwaImportException(
                messageRu = "$section: поле «$key» должно быть целым числом.",
                section = section,
                field = key,
            )
    }

    private fun JsonNode.Obj.optionalString(key: String): String? =
        when (val n = map[key]) {
            null, JsonNode.Null -> null
            is JsonNode.Str -> n.value
            else ->
                throw PwaImportException(
                    messageRu = "Поле «$key» должно быть строкой.",
                    field = key,
                )
        }

    private fun JsonNode.Obj.requireNode(
        key: String,
        section: String,
        index: Int,
    ): JsonNode =
        map[key]
            ?: throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — отсутствует поле $key.",
                section = section,
                field = key,
            )

    private fun JsonNode.Obj.requireNonBlankString(
        key: String,
        section: String,
        index: Int,
    ): String {
        val n =
            map[key] as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — поле $key должно быть строкой.",
                    section = section,
                    field = key,
                )
        if (n.value.trim().isEmpty() || n.value.length > PwaImportLimits.ID_MAX && key == "id") {
            if (n.value.trim().isEmpty()) {
                throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — пустой $key.",
                    section = section,
                    field = key,
                )
            }
        }
        if (key == "id" && (n.value.trim().isEmpty() || n.value.length > PwaImportLimits.ID_MAX)) {
            throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — недопустимый ID.",
                section = section,
                field = "id",
            )
        }
        return n.value
    }

    private fun JsonNode.Obj.requireText(
        key: String,
        section: String,
        index: Int,
        maxLen: Int,
        required: Boolean,
    ): String {
        val n =
            map[key] as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — поле $key должно быть строкой.",
                    section = section,
                    field = key,
                )
        if (n.value.length > maxLen) {
            throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — поле $key слишком длинное.",
                section = section,
                field = key,
            )
        }
        if (required && n.value.trim().isEmpty()) {
            throw PwaImportException(
                messageRu = "$section: запись ${index + 1} — поле $key обязательно.",
                section = section,
                field = key,
            )
        }
        return n.value
    }

    private fun JsonNode.Obj.requireDate(
        key: String,
        section: String,
        index: Int,
        allowEmpty: Boolean,
    ): String {
        val n =
            map[key] as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — поле $key должно быть строкой.",
                    section = section,
                    field = key,
                )
        if (allowEmpty && n.value.isEmpty()) return ""
        requireCalendarDate(n.value, section, key, index)
        return n.value
    }

    private fun JsonNode.Obj.optionalCreatedAt(
        section: String,
        index: Int,
    ): String? {
        val n = map["createdAt"] ?: return null
        if (n is JsonNode.Null) return null
        val s =
            n as? JsonNode.Str
                ?: throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — createdAt должен быть строкой.",
                    section = section,
                    field = "createdAt",
                )
        // PWA: Date.parse must not be NaN
        try {
            java.time.Instant.parse(s.value)
        } catch (_: Exception) {
            // also accept other ISO-ish forms that Date.parse accepts; use offset datetime leniently
            val ok =
                runCatching {
                    java.time.OffsetDateTime.parse(s.value)
                }.isSuccess ||
                    runCatching {
                        java.time.LocalDateTime.parse(s.value)
                    }.isSuccess
            if (!ok) {
                throw PwaImportException(
                    messageRu = "$section: запись ${index + 1} — некорректный createdAt.",
                    section = section,
                    field = "createdAt",
                )
            }
        }
        return s.value
    }
}
