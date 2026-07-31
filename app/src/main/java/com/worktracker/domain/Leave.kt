package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.pay.PaySettings
import com.worktracker.util.DayRange
import java.time.LocalDate

data class LeaveSummary(
    val yearRange: DayRange,
    val entitlementDays: Double,
    val takenDays: Int,
    val takenHours: Double
) {
    val remainingDays: Double get() = entitlementDays - takenDays
}

object LeaveEngine {

    /** The leave year (start month/day, spanning one year) that contains [todayEpochDay]. */
    fun currentLeaveYear(todayEpochDay: Long, settings: PaySettings): DayRange {
        val today = LocalDate.ofEpochDay(todayEpochDay)
        var start = leaveYearStart(today.year, settings)
        if (today.isBefore(start)) start = leaveYearStart(today.year - 1, settings)
        val end = start.plusYears(1)
        return DayRange(start.toEpochDay(), end.toEpochDay())
    }

    private fun leaveYearStart(year: Int, settings: PaySettings): LocalDate {
        val month = settings.leaveYearStartMonth.coerceIn(1, 12)
        val monthLength = LocalDate.of(year, month, 1).lengthOfMonth()
        val day = settings.leaveYearStartDay.coerceIn(1, monthLength)
        return LocalDate.of(year, month, day)
    }

    fun summarise(records: List<DayRecord>, settings: PaySettings, todayEpochDay: Long): LeaveSummary {
        val range = currentLeaveYear(todayEpochDay, settings)
        val leave = records.filter {
            it.recordType == RecordType.ANNUAL_LEAVE && it.epochDay in range
        }
        return LeaveSummary(
            yearRange = range,
            entitlementDays = settings.leaveEntitlementDays,
            takenDays = leave.size,
            takenHours = leave.sumOf { it.hours }
        )
    }
}
