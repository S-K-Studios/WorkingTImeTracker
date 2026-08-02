package com.worktracker.domain

import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.Dates

/**
 * A repeating work pattern of 1–4 weeks. [weeks] holds one [WeeklySchedule] per pattern week
 * (week 1 first); a single-entry list means "repeats every week" (the common case).
 * [anchorEpochDay] is any day inside what the user considers "week 1" of the pattern — used only
 * to work out which week of the pattern a given week falls on.
 */
data class Rota(val weeks: List<WeeklySchedule>, val anchorEpochDay: Long) {

    /** The schedule that applies to the week starting on [weekStartEpochDay] (a Monday). */
    fun forWeek(weekStartEpochDay: Long): WeeklySchedule {
        if (weeks.size <= 1) return weeks.firstOrNull() ?: WeeklySchedule()
        val anchorMonday = Dates.weekOf(if (anchorEpochDay > 0L) anchorEpochDay else weekStartEpochDay).startEpochDay
        val diffWeeks = Math.floorDiv(weekStartEpochDay - anchorMonday, 7L)
        val idx = Math.floorMod(diffWeeks, weeks.size.toLong()).toInt()
        return weeks[idx]
    }

    /** Expected hours for a specific day, resolving which pattern week it falls in. */
    fun expectedFor(epochDay: Long): Double =
        forWeek(Dates.weekOf(epochDay).startEpochDay).expectedFor(Dates.mondayIndex(epochDay))

    companion object {
        fun single(schedule: WeeklySchedule) = Rota(listOf(schedule), 0L)
    }
}
