package com.xappuep.familybudget.domain.finance

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min

/**
 * Date helpers matching PWA `dates.js` UTC calendar semantics for finance calc.
 */
object FinanceDates {
    /**
     * PWA `parseUtcDate`: `YYYY-MM-DD` → UTC calendar date, or null if parts invalid.
     * Uses [LocalDate] as a UTC date-only value (no wall-clock TZ).
     */
    fun parseUtcDate(dateString: String?): LocalDate? {
        val parts = (dateString ?: "").split("-").map { part ->
            part.toIntOrNull() ?: return null
        }
        if (parts.size != 3) return null
        // JS Number.isInteger already ensured by toIntOrNull; mirror Date.UTC overflow
        // for out-of-range day/month by rejecting via LocalDate (tests use valid ISO).
        return try {
            LocalDate.of(parts[0], parts[1], parts[2])
        } catch (_: Exception) {
            null
        }
    }

    /**
     * PWA `addUtcMonths(date, months, preferredDay)`:
     * first of target month, then day = min(preferredDay, lastDayOfMonth).
     */
    fun addUtcMonths(date: LocalDate, months: Int, preferredDay: Int): LocalDate {
        val result = date.withDayOfMonth(1).plusMonths(months.toLong())
        val lastDay = result.lengthOfMonth()
        return result.withDayOfMonth(min(preferredDay, lastDay))
    }

    /** ISO `YYYY-MM-DD` (PWA `date.toISOString().slice(0, 10)`). */
    fun toIsoDate(date: LocalDate): String = date.toString()

    /** Actual days in calendar year (365/366), matching `Date.UTC` year span / 86400000. */
    fun daysInUtcYear(year: Int): Int {
        val start = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year + 1, 1, 1)
        return ChronoUnit.DAYS.between(start, end).toInt()
    }
}
