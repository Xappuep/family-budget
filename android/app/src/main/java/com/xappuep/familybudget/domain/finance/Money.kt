package com.xappuep.familybudget.domain.finance

/**
 * Money helpers matching PWA `money.js`.
 * Amounts are Long kopecks. Rounding matches JS `Math.round` (half toward +∞).
 */
object Money {
    /** PWA `toPositiveNumber` for Long kopecks. */
    fun coerceNonNegative(value: Long): Long = if (value >= 0L) value else 0L

    /** PWA `toPositiveNumber` for rates / Doubles. */
    fun coerceNonNegative(value: Double): Double =
        if (value.isFinite() && value >= 0.0) value else 0.0

    /**
     * JS `Math.round` → Long.
     * Ties (*.5) round toward +∞, matching ES and Java `Math.round(double)`.
     */
    fun jsRound(value: Double): Long = Math.round(value)
}
