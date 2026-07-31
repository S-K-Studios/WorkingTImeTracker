package com.worktracker.util

import java.time.LocalDate

/** A half-open range of epoch-days [start, end). */
data class DayRange(val startEpochDay: Long, val endEpochDayExclusive: Long) {
    fun days(): List<Long> = (startEpochDay until endEpochDayExclusive).toList()
    operator fun contains(epochDay: Long) = epochDay in startEpochDay until endEpochDayExclusive
}

/** Week (Monday-based) and month helpers, all in epoch-day units. */
object Dates {

    fun today(): Long = LocalDate.now().toEpochDay()

    fun toLocalDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    /** 0 = Monday … 6 = Sunday. */
    fun mondayIndex(epochDay: Long): Int = toLocalDate(epochDay).dayOfWeek.value - 1

    fun weekOf(epochDay: Long): DayRange {
        val start = epochDay - mondayIndex(epochDay)
        return DayRange(start, start + 7)
    }

    fun weekOffset(epochDay: Long, weeks: Int): DayRange = weekOf(epochDay + weeks * 7L)

    fun monthOf(epochDay: Long): DayRange {
        val d = toLocalDate(epochDay).withDayOfMonth(1)
        val start = d.toEpochDay()
        val end = d.plusMonths(1).toEpochDay()
        return DayRange(start, end)
    }

    fun monthOffset(epochDay: Long, months: Int): DayRange {
        val d = toLocalDate(epochDay).plusMonths(months.toLong())
        return monthOf(d.toEpochDay())
    }
}
