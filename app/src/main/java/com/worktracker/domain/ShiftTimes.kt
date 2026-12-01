package com.worktracker.domain

import com.worktracker.data.DayRecord

/** Start / finish / break arithmetic for the Edit Day shift section. Pure, so it is unit-testable. */
object ShiftTimes {
    const val DAY_MINUTES = 24 * 60
    const val UNSET = -1
    val BREAK_CHIPS = listOf(0, 15, 30, 45, 60)

    fun isValid(minute: Int) = minute in 0 until DAY_MINUTES

    /** Minutes from [start] to [finish]; a finish at or before the start crosses midnight (next day). */
    fun spanMinutes(start: Int, finish: Int): Int? {
        if (!isValid(start) || !isValid(finish)) return null
        return if (finish > start) finish - start else finish - start + DAY_MINUTES
    }

    fun isOvernight(start: Int, finish: Int) = isValid(start) && isValid(finish) && finish <= start

    /** Gross hours between start and finish, capped at 24. Null when either time is unset. */
    fun grossHours(start: Int, finish: Int): Double? = spanMinutes(start, finish)?.let { it / 60.0 }

    /** Net worked hours = span minus unpaid break, never below zero. */
    fun netHours(start: Int, finish: Int, breakMinutes: Int): Double? =
        grossHours(start, finish)?.let { (it - breakMinutes.coerceAtLeast(0) / 60.0).coerceAtLeast(0.0) }

    /** Net hours from a plain hours value and a break. */
    fun netFromHours(hours: Double, breakMinutes: Int): Double =
        (hours - breakMinutes.coerceAtLeast(0) / 60.0).coerceAtLeast(0.0)

    /** "HH:mm", or "--:--" when unset. */
    fun format(minute: Int): String =
        if (!isValid(minute)) "--:--" else "%02d:%02d".format(minute / 60, minute % 60)

    fun minuteOf(hour: Int, minute: Int) = hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59)

    /** The section opens by itself only when the saved shift already has times or a break. */
    fun expandedByDefault(record: DayRecord?): Boolean =
        record != null && (record.hasTimes || record.breakMinutes > 0)

    /** Whether [minutes] matches one of the quick break chips. */
    fun isChip(minutes: Int) = minutes in BREAK_CHIPS
}
