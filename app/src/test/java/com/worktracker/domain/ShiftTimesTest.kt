package com.worktracker.domain

import com.worktracker.data.BackupManager
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Edit Day "Start, finish & breaks" section: arithmetic, overnight, breaks, section state, persistence defaults. */
class ShiftTimesTest {
    private fun m(h: Int, min: Int = 0) = ShiftTimes.minuteOf(h, min)

    @Test fun standardDayShift() {
        assertEquals(8.0, ShiftTimes.grossHours(m(9), m(17))!!, 1e-9)
        assertEquals(7.5, ShiftTimes.netHours(m(9), m(17), 30)!!, 1e-9)
        assertFalse(ShiftTimes.isOvernight(m(9), m(17)))
    }

    @Test fun overnightShiftCrossesMidnight() {
        assertEquals(10.0, ShiftTimes.grossHours(m(22), m(8))!!, 1e-9)
        assertEquals(9.25, ShiftTimes.netHours(m(22), m(8), 45)!!, 1e-9)
        assertTrue(ShiftTimes.isOvernight(m(22), m(8)))
        assertEquals(30, ShiftTimes.spanMinutes(m(23, 45), m(0, 15)))
    }

    @Test fun equalStartAndFinishIsTreatedAsFullDay() {
        assertEquals(24.0, ShiftTimes.grossHours(m(6), m(6))!!, 1e-9)
    }

    @Test fun breakDeductionNeverGoesNegative() {
        assertEquals(0.0, ShiftTimes.netHours(m(9), m(9, 30), 60)!!, 1e-9)
        assertEquals(7.0, ShiftTimes.netFromHours(8.0, 60), 1e-9)
        assertEquals(8.0, ShiftTimes.netFromHours(8.0, -15), 1e-9)
        assertEquals(0.0, ShiftTimes.netFromHours(0.5, 90), 1e-9)
    }

    @Test fun unsetOrInvalidTimesGiveNothing() {
        assertNull(ShiftTimes.grossHours(ShiftTimes.UNSET, m(17)))
        assertNull(ShiftTimes.netHours(m(9), 1440, 0))
        assertEquals("--:--", ShiftTimes.format(ShiftTimes.UNSET))
        assertEquals("07:05", ShiftTimes.format(m(7, 5)))
        assertEquals("23:59", ShiftTimes.format(m(23, 59)))
    }

    @Test fun breakChipsAreTheQuickMinutes() {
        assertEquals(listOf(0, 15, 30, 45, 60), ShiftTimes.BREAK_CHIPS)
        assertTrue(ShiftTimes.isChip(45)); assertFalse(ShiftTimes.isChip(20))
    }

    private fun rec(start: Int = -1, finish: Int = -1, brk: Int = 0) =
        DayRecord(1, 20000, RecordType.WORKED.name, 7.5, true, breakMinutes = brk, startMinute = start, finishMinute = finish)

    @Test fun sectionIsCollapsedUnlessTheShiftAlreadyHasTimesOrABreak() {
        assertFalse(ShiftTimes.expandedByDefault(null))
        assertFalse(ShiftTimes.expandedByDefault(rec()))
        assertTrue(ShiftTimes.expandedByDefault(rec(brk = 30)))
        assertTrue(ShiftTimes.expandedByDefault(rec(start = m(9), finish = m(17))))
        assertFalse("only one time set is not a complete pair", ShiftTimes.expandedByDefault(rec(start = m(9))))
    }

    @Test fun existingShiftFieldsRemainIntactWhenTimesAreAdded() {
        val base = DayRecord(7, 20001, RecordType.WORKED.name, 8.0, true, note = "Cover", rateOverride = 15.0,
            breakMinutes = 30, nightShift = true, extraPay = 12.5, extraLabel = "Bonus", customAllowances = "Lead")
        val timed = base.copy(startMinute = m(22), finishMinute = m(6, 30))
        assertEquals("Cover", timed.note); assertEquals(15.0, timed.rateOverride!!, 0.0)
        assertEquals(30, timed.breakMinutes); assertTrue(timed.nightShift)
        assertEquals(12.5, timed.extraPay, 0.0); assertEquals("Bonus", timed.extraLabel); assertEquals("Lead", timed.customAllowances)
        assertTrue(timed.hasTimes); assertEquals(7.5, timed.paidHours, 1e-9)
        assertFalse(base.hasTimes) // defaults: nothing recorded
        assertEquals(-1, base.startMinute); assertEquals(-1, base.finishMinute)
    }

    @Test fun quickLogOvertimeDropsClockTimesBecauseHoursChanged() {
        val cell = DayCell(20000, DayStatus.WORKED_CONFIRMED, 7.5, 7.5, rec(start = m(9), finish = m(16, 30)))
        val r = QuickLog.overtimeRecord(1, cell, 30)!!
        assertEquals(8.0, r.hours, 1e-9); assertFalse(r.hasTimes)
    }

    @Test fun backupRoundTripKeepsTimesAndToleratesOldBackups() {
        val snap = BackupManager.Snapshot(emptyList(), listOf(rec(start = m(22), finish = m(6), brk = 30)),
            com.worktracker.pay.TaxConfigSet.DEFAULT, com.worktracker.notify.ReminderSettings())
        val back = BackupManager.import(BackupManager.export(snap))
        val r = back.records.single()
        assertEquals(m(22), r.startMinute); assertEquals(m(6), r.finishMinute); assertEquals(30, r.breakMinutes)
        // A pre-1.9.2 backup has no time fields: they restore as "not recorded".
        var old = BackupManager.export(snap)
        for (k in listOf("startMinute", "finishMinute")) {
            old = old.replace(Regex("\"$k\"\\s*:\\s*-?[0-9]+\\s*,"), "").replace(Regex(",\\s*\"$k\"\\s*:\\s*-?[0-9]+"), "")
        }
        assertFalse(old.contains("startMinute")); assertFalse(old.contains("finishMinute"))
        val legacy = BackupManager.import(old).records.single()
        assertEquals(-1, legacy.startMinute); assertEquals(-1, legacy.finishMinute)
    }
}
