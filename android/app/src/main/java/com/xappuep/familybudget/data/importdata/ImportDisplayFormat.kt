package com.xappuep.familybudget.data.importdata

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** User-facing display helpers for the import wizard (does not mutate stored values). */
object ImportDisplayFormat {
    private val dateTimeRu: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale("ru"))

    fun formatInstant(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return "—"
        return try {
            val instant = Instant.parse(iso)
            ZonedDateTime.ofInstant(instant, zone).format(dateTimeRu)
        } catch (_: Exception) {
            try {
                // exportedAt may already be offset datetime
                ZonedDateTime.parse(iso).withZoneSameInstant(zone).format(dateTimeRu)
            } catch (_: Exception) {
                iso
            }
        }
    }

    /** Russian plural: 1 запись, 2 записи, 5 записей. */
    fun recordsWord(n: Int): String {
        val nAbs = kotlin.math.abs(n) % 100
        val n1 = nAbs % 10
        return when {
            nAbs in 11..14 -> "записей"
            n1 == 1 -> "запись"
            n1 in 2..4 -> "записи"
            else -> "записей"
        }
    }

    fun formatRecordCount(n: Int): String = "$n ${recordsWord(n)}"
}
