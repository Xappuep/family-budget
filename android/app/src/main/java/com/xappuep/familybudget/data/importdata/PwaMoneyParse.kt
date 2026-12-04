package com.xappuep.familybudget.data.importdata

/**
 * Parse JSON number literals as money (Long kopecks) without Float/Double.
 */
object PwaMoneyParse {
    fun requireSafeIntegerMoney(
        node: JsonNode,
        section: String,
        field: String,
        index: Int,
        allowZero: Boolean,
        allowNegative: Boolean,
    ): Long {
        val literal =
            when (node) {
                is JsonNode.Num -> node.literal
                else ->
                    fail(section, field, index, "денежная сумма должна быть целым числом (копейки)")
            }
        if (literal.contains('.') || literal.contains('e', ignoreCase = true)) {
            fail(section, field, index, "дробные или экспоненциальные денежные значения запрещены")
        }
        val value =
            try {
                literal.toLong()
            } catch (_: NumberFormatException) {
                fail(section, field, index, "денежная сумма вне диапазона Long / неверный формат")
            }
        if (value < PwaImportLimits.SAFE_INTEGER_MIN || value > PwaImportLimits.SAFE_INTEGER_MAX) {
            fail(section, field, index, "сумма вне диапазона JavaScript SafeInteger")
        }
        if (!allowNegative && value < 0) {
            fail(section, field, index, "отрицательная сумма недопустима для этого поля")
        }
        if (!allowZero && value <= 0L) {
            fail(section, field, index, "сумма должна быть положительной")
        }
        return value
    }

    fun requireFiniteAnnualRate(
        node: JsonNode,
        section: String,
        field: String,
        index: Int,
    ): Double {
        val literal =
            when (node) {
                is JsonNode.Num -> node.literal
                else -> fail(section, field, index, "ставка должна быть числом")
            }
        val value =
            try {
                literal.toDouble()
            } catch (_: NumberFormatException) {
                fail(section, field, index, "некорректная процентная ставка")
            }
        if (!value.isFinite() ||
            value < PwaImportLimits.ANNUAL_RATE_MIN ||
            value > PwaImportLimits.ANNUAL_RATE_MAX
        ) {
            fail(section, field, index, "процентная ставка вне допустимого диапазона 0…100")
        }
        return value
    }

    fun checkedSum(values: List<Long>, section: String, field: String): Long {
        var sum = 0L
        for (v in values) {
            try {
                sum = Math.addExact(sum, v)
            } catch (_: ArithmeticException) {
                throw PwaImportException(
                    messageRu = "$section: переполнение при суммировании поля $field.",
                    section = section,
                    field = field,
                )
            }
            if (sum < PwaImportLimits.SAFE_INTEGER_MIN || sum > PwaImportLimits.SAFE_INTEGER_MAX) {
                throw PwaImportException(
                    messageRu = "$section: сумма поля $field вне SafeInteger.",
                    section = section,
                    field = field,
                )
            }
        }
        return sum
    }

    private fun fail(
        section: String,
        field: String,
        index: Int,
        detail: String,
    ): Nothing =
        throw PwaImportException(
            messageRu = "$section: запись ${index + 1}, поле $field — $detail.",
            section = section,
            field = field,
        )
}
