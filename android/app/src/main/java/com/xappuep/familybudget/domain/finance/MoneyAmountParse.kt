package com.xappuep.familybudget.domain.finance

/**
 * Parse user-entered Russian money text into Long kopecks **once**.
 * Accepts comma or dot as decimal separator; spaces as thousand separators.
 * Rejects empty / non-finite / more than 2 decimal digits / negative.
 */
object MoneyAmountParse {
    sealed class Result {
        data class Ok(val minor: Long) : Result()

        data class Err(val messageRu: String) : Result()
    }

    fun parseToMinor(raw: String): Result {
        val trimmed = raw.trim().replace('\u00A0', ' ').replace(" ", "")
        if (trimmed.isEmpty()) {
            return Result.Err("Введите сумму.")
        }
        if (trimmed.startsWith("-")) {
            return Result.Err("Сумма должна быть больше нуля.")
        }

        val normalized =
            when {
                trimmed.contains(',') && trimmed.contains('.') -> {
                    // Prefer last separator as decimal if both present is ambiguous — refuse.
                    return Result.Err("Некорректная сумма.")
                }
                trimmed.contains(',') -> trimmed.replace(',', '.')
                else -> trimmed
            }

        val parts = normalized.split('.')
        if (parts.size > 2) {
            return Result.Err("Некорректная сумма.")
        }
        val rublesPart = parts[0]
        val fracPart = parts.getOrNull(1).orEmpty()
        if (rublesPart.isEmpty() || !rublesPart.all { it.isDigit() }) {
            return Result.Err("Некорректная сумма.")
        }
        if (fracPart.length > 2 || fracPart.any { !it.isDigit() }) {
            return Result.Err("Некорректная сумма.")
        }
        val rubles = rublesPart.toLongOrNull() ?: return Result.Err("Слишком большая сумма.")
        val fracPadded = fracPart.padEnd(2, '0')
        val kopecks = if (fracPadded.isEmpty()) 0 else fracPadded.toInt()
        if (rubles > (Long.MAX_VALUE - kopecks) / 100L) {
            return Result.Err("Слишком большая сумма.")
        }
        val minor = rubles * 100L + kopecks
        if (minor <= 0L) {
            return Result.Err("Сумма должна быть больше нуля.")
        }
        return Result.Ok(minor)
    }
}
