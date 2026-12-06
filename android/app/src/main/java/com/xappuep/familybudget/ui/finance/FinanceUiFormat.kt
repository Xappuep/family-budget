package com.xappuep.familybudget.ui.finance

import com.xappuep.familybudget.data.importdata.ImportMoneyFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object FinanceUiFormat {
    private val displayDate =
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))
    private val shortDate =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru"))

    fun money(minor: Long): String = ImportMoneyFormat.formatMinor(minor)

    fun moneySigned(
        minor: Long,
        income: Boolean,
    ): String {
        val body = money(minor)
        return if (income) "+$body" else "−$body"
    }

    fun todayIso(): String =
        LocalDate.now(ZoneId.systemDefault()).toString()

    fun formatDate(iso: String): String {
        return try {
            LocalDate.parse(iso).format(displayDate)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatDateShort(iso: String): String {
        if (iso.isBlank()) return "—"
        return try {
            LocalDate.parse(iso).format(shortDate)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatDateOrToday(iso: String): String =
        if (iso == todayIso()) "Сегодня" else formatDate(iso)

    fun typeLabelRu(type: String): String =
        when (type) {
            "income" -> "Доход"
            "expense" -> "Расход"
            "transfer" -> "Перевод"
            else -> type
        }

    fun goalTypeLabelRu(type: String): String =
        when (type) {
            "deposit" -> "Вклад"
            "credit" -> "Кредит"
            else -> type
        }

    fun capitalizationRu(value: String): String =
        when (value) {
            "monthly" -> "Ежемесячная"
            "none" -> "Без капитализации"
            else -> value
        }

    fun periodLabelRu(period: String): String =
        when (period) {
            "month" -> "Месяц"
            "year" -> "Год"
            "all" -> "Всё"
            "custom" -> "Период"
            else -> period
        }

    fun isoFromMillis(millis: Long): String =
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toString()

    fun millisFromIso(iso: String): Long? =
        try {
            LocalDate.parse(iso)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }

    fun validateCustomPeriod(
        from: String,
        to: String,
    ): String? {
        if (from.isBlank() || to.isBlank()) {
            return "Укажите обе даты периода."
        }
        return try {
            val a = LocalDate.parse(from)
            val b = LocalDate.parse(to)
            if (a.isAfter(b)) {
                "Дата начала не может быть позже даты окончания."
            } else {
                null
            }
        } catch (_: Exception) {
            "Некорректный диапазон дат. Выберите даты заново."
        }
    }
}
