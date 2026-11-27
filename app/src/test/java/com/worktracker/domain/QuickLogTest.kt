package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (c) Home quick-log: Log Today's Pattern, +30m and +1h state transitions (with Undo). */
class QuickLogTest {
    private val day = 20_000L
    private val job = 7L

    private fun pending(expected: Double = 7.5) = DayCell(day, DayStatus.WORKED_PENDING, expected, expected, null)
    private fun rest() = DayCell(day, DayStatus.REST, 0.0, 0.0, null)
    private fun worked(hours: Double, confirmed: Boolean = true): DayCell {
        val r = DayRecord(job, day, RecordType.WORKED.name, hours, confirmed)
        return DayCell(day, if (confirmed) DayStatus.WORKED_CONFIRMED else DayStatus.WORKED_PENDING, 7.5, hours, r)
    }
    private fun leave() = DayCell(day, DayStatus.ANNUAL_LEAVE, 7.5, 7.5, DayRecord(job, day, RecordType.ANNUAL_LEAVE.name, 7.5, true))

    @Test fun patternLogsScheduledPendingDayAsConfirmedWorked() {
        val r = QuickLog.patternRecord(job, pending())!!
        assertEquals(RecordType.WORKED.name, r.type); assertEquals(7.5, r.hours, 0.0); assertTrue(r.confirmed)
        assertEquals(job, r.jobId); assertEquals(day, r.epochDay)
    }

    @Test fun patternDoesNotApplyOnceLoggedOrOnRestDays() {
        assertNull(QuickLog.patternRecord(job, worked(7.5)))
        assertNull(QuickLog.patternRecord(job, rest()))
        assertNull(QuickLog.patternRecord(job, leave()))
        assertNull(QuickLog.patternRecord(job, pending(0.0)))
    }

    @Test fun plus30AddsHalfAnHourToAnExistingShift() {
        val r = QuickLog.overtimeRecord(job, worked(7.5), 30)!!
        assertEquals(8.0, r.hours, 1e-9); assertTrue(r.confirmed)
    }

    @Test fun plus1hOnAScheduledButUnloggedDayLogsPatternPlusOvertime() {
        val r = QuickLog.overtimeRecord(job, pending(), 60)!!
        assertEquals(8.5, r.hours, 1e-9); assertTrue(r.confirmed); assertEquals(RecordType.WORKED.name, r.type)
    }

    @Test fun restDayCreatesAnAdHocOvertimeEntry() {
        val r = QuickLog.overtimeRecord(job, rest(), 30)!!
        assertEquals(0.5, r.hours, 1e-9); assertTrue(r.confirmed); assertEquals(RecordType.WORKED.name, r.type)
        assertEquals(1.0, QuickLog.overtimeRecord(job, rest(), 60)!!.hours, 1e-9)
    }

    @Test fun chipsStackAndKeepOtherFields() {
        val first = QuickLog.overtimeRecord(job, rest(), 30)!!
        val second = QuickLog.overtimeRecord(job, DayCell(day, DayStatus.WORKED_CONFIRMED, 0.0, first.hours, first), 60)!!
        assertEquals(1.5, second.hours, 1e-9)
        val withNote = DayRecord(job, day, RecordType.WORKED.name, 7.5, true, note = "Cover", breakMinutes = 30, nightShift = true)
        val kept = QuickLog.overtimeRecord(job, DayCell(day, DayStatus.WORKED_CONFIRMED, 7.5, 7.5, withNote), 30)!!
        assertEquals("Cover", kept.note); assertEquals(30, kept.breakMinutes); assertTrue(kept.nightShift)
    }

    @Test fun unconfirmedStoredShiftBecomesConfirmed() {
        val r = QuickLog.overtimeRecord(job, worked(6.0, confirmed = false), 30)!!
        assertEquals(6.5, r.hours, 1e-9); assertTrue(r.confirmed)
    }

    @Test fun notAvailableOnLeaveSickOrBankHolidayRecords() {
        assertFalse(QuickLog.overtimeAvailable(leave()))
        assertNull(QuickLog.overtimeRecord(job, leave(), 30))
        assertTrue(QuickLog.overtimeAvailable(rest())); assertTrue(QuickLog.overtimeAvailable(pending())); assertTrue(QuickLog.overtimeAvailable(worked(7.5)))
    }

    @Test fun capsAtTwentyFourHoursAndRejectsNonPositiveMinutes() {
        assertEquals(24.0, QuickLog.overtimeRecord(job, worked(23.75), 60)!!.hours, 1e-9)
        assertNull(QuickLog.overtimeRecord(job, rest(), 0)); assertNull(QuickLog.overtimeRecord(job, rest(), -30))
    }

    @Test fun undoRestoresThePreviousStateFromTheCell() {
        // Home's Undo: no previous record -> clear the day; otherwise re-upsert the old record.
        val cell = worked(7.5)
        val previous = cell.record
        val updated = QuickLog.overtimeRecord(job, cell, 30)!!
        assertNotNull(previous); assertEquals(7.5, previous!!.hours, 0.0); assertEquals(8.0, updated.hours, 1e-9)
        assertNull(rest().record)
    }
}
