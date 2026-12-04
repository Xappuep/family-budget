package com.xappuep.familybudget.data.importdata

/**
 * Formats Long kopecks as Russian money text without Double.
 * Example: 200_000 → «2 000,00 ₽»; 25_050 → «250,50 ₽».
 */
object ImportMoneyFormat {
    fun formatMinor(minor: Long): String {
        if (minor == Long.MIN_VALUE) {
            return "-92 233 720 368 547 758,08 ₽"
        }
        val negative = minor < 0
        val abs = kotlin.math.abs(minor)
        val rubles = abs / 100L
        val kopecks = (abs % 100L).toInt()
        val grouped = groupThousands(rubles)
        val body = "%s,%02d ₽".format(grouped, kopecks)
        return if (negative) "-$body" else body
    }

    private fun groupThousands(value: Long): String {
        if (value < 1000L) return value.toString()
        val sb = StringBuilder()
        var n = value
        var first = true
        while (n > 0) {
            val part = (n % 1000L).toInt()
            n /= 1000L
            val chunk =
                if (n > 0) {
                    "%03d".format(part)
                } else {
                    part.toString()
                }
            if (!first) {
                sb.insert(0, ' ')
            }
            sb.insert(0, chunk)
            first = false
        }
        return sb.toString()
    }
}
