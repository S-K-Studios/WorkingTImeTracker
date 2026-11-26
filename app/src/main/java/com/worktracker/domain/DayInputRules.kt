package com.worktracker.domain

/** Validation for the Edit Day form, kept pure so it is unit-testable. */
object DayInputRules {
    const val MAX_HOURS = 24.0
    const val MAX_RATE = 1_000.0

    /** Hours from user text: null when not a number, otherwise clamped to 0..24. */
    fun parseHours(text: String): Double? {
        val v = text.trim().toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite()) return null
        return v.coerceIn(0.0, MAX_HOURS)
    }

    /** True when [text] parses but had to be capped (over 24 hours). */
    fun exceedsMaxHours(text: String): Boolean = (text.trim().toDoubleOrNull() ?: 0.0) > MAX_HOURS

    /** Unpaid break in minutes: blank/invalid = 0, never longer than the shift itself. */
    fun parseBreakMinutes(text: String, hours: Double): Int {
        val m = text.trim().toIntOrNull() ?: 0
        return m.coerceIn(0, (hours * 60).toInt())
    }

    /** Optional hourly-rate override: null unless a positive, sane number. */
    fun parseRate(text: String): Double? {
        val v = text.trim().toDoubleOrNull() ?: return null
        return v.takeIf { it > 0.0 && it <= MAX_RATE }
    }
}
