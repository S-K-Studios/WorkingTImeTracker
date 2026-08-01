package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.pay.PaySettings
import com.worktracker.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Test

class LeaveEngineTest {

    private val settings = PaySettings(leaveEntitlementDays = 28.0, leaveYearStartMonth = 1, leaveYearStartDay = 1)
    private val today = Dates.today()

    private fun leaveDay(epochDay: Long, hours: Double = 7.5) =
        DayRecord(1L, epochDay, RecordType.ANNUAL_LEAVE.name, hours, confirmed = true)

    @Test
    fun countsLeaveWithinCurrentLeaveYear() {
        val year = LeaveEngine.currentLeaveYear(today, settings)
        val recs = listOf(
            leaveDay(year.startEpochDay),
            leaveDay(year.startEpochDay + 10),
            leaveDay(year.startEpochDay + 20),
            // Outside the leave year — must not count.
            leaveDay(year.startEpochDay - 5),
            leaveDay(year.endEpochDayExclusive + 3)
        )
        val s = LeaveEngine.summarise(recs, settings, today)
        assertEquals(3, s.takenDays)
        assertEquals(25.0, s.remainingDays, 0.001)
        assertEquals(22.5, s.takenHours, 0.001)
    }

    @Test
    fun sickAndWorkedDoNotCountAsLeave() {
        val year = LeaveEngine.currentLeaveYear(today, settings)
        val recs = listOf(
            DayRecord(1L, year.startEpochDay, RecordType.WORKED.name, 7.5, confirmed = true),
            DayRecord(1L, year.startEpochDay + 1, RecordType.SICK.name, 7.5, confirmed = true)
        )
        val s = LeaveEngine.summarise(recs, settings, today)
        assertEquals(0, s.takenDays)
        assertEquals(28.0, s.remainingDays, 0.001)
    }
}
