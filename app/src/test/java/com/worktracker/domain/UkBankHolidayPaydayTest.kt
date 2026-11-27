package com.worktracker.domain

import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaydayRule
import com.worktracker.pay.UkNation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** (a) Offline UK bank-holiday calendar 2026-2035 and monthly payday shifting by region. */
class UkBankHolidayPaydayTest {
    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)
    private val ew = UkNation.ENGLAND_WALES
    private val sc = UkNation.SCOTLAND
    private val ni = UkNation.NORTHERN_IRELAND

    private fun has(y: Int, m: Int, d: Int, n: UkNation) = BankHolidays.isBankHoliday(date(y, m, d), n)

    @Test fun goodFridayAndEasterMonday2026() {
        assertTrue(has(2026, 4, 3, ew)); assertTrue(has(2026, 4, 3, sc)); assertTrue(has(2026, 4, 3, ni))
        assertTrue(has(2026, 4, 6, ew)); assertTrue(has(2026, 4, 6, ni))
        assertFalse("Easter Monday is not a Scottish bank holiday", has(2026, 4, 6, sc))
        assertEquals("Good Friday", BankHolidays.nameOf(date(2026, 4, 3), ew))
        assertEquals("Easter Monday", BankHolidays.nameOf(date(2027, 3, 29), ew))
    }

    @Test fun mayAndAugustBankHolidays2026() {
        assertTrue(has(2026, 5, 4, ew)); assertTrue(has(2026, 5, 4, sc)); assertTrue(has(2026, 5, 4, ni))
        assertTrue(has(2026, 5, 25, ew)); assertTrue(has(2026, 5, 25, sc))
        assertTrue("last Monday of August", has(2026, 8, 31, ew)); assertTrue(has(2026, 8, 31, ni))
        assertFalse(has(2026, 8, 31, sc))
        assertTrue("first Monday of August in Scotland", has(2026, 8, 3, sc))
        assertFalse(has(2026, 8, 3, ew))
    }

    @Test fun nationSpecificDays() {
        assertTrue(has(2026, 3, 17, ni)); assertFalse(has(2026, 3, 17, ew))      // St Patrick's Day
        assertTrue(has(2026, 7, 13, ni))                                           // Boyne, 12 Jul is a Sunday
        assertTrue(has(2026, 11, 30, sc)); assertFalse(has(2026, 11, 30, ew))      // St Andrew's Day
        assertTrue(has(2030, 12, 2, sc))                                           // 30 Nov 2030 is a Saturday
    }

    @Test fun christmasAndBoxingDaySubstitution() {
        // Friday 25 Dec 2026: Boxing Day (Saturday) moves to Monday 28.
        assertTrue(has(2026, 12, 25, ew)); assertTrue(has(2026, 12, 28, ew)); assertFalse(has(2026, 12, 26, ew))
        // Saturday 25 Dec 2027: Mon 27 and Tue 28.
        assertTrue(has(2027, 12, 27, ew)); assertTrue(has(2027, 12, 28, ew)); assertFalse(has(2027, 12, 25, ew))
        // Monday 25 Dec 2028: normal Mon + Tue.
        assertTrue(has(2028, 12, 25, sc)); assertTrue(has(2028, 12, 26, sc))
        // Sunday 25 Dec 2033: Boxing Day Mon 26, Christmas substitute Tue 27.
        assertTrue(has(2033, 12, 26, ni)); assertTrue(has(2033, 12, 27, ni)); assertFalse(has(2033, 12, 25, ni))
    }

    @Test fun newYearSubstitution() {
        assertTrue(has(2027, 1, 1, ew)); assertTrue("Scottish 2 Jan on Saturday moves to Monday", has(2027, 1, 4, sc))
        assertFalse(has(2027, 1, 4, ew))
        assertTrue("1 Jan 2028 is a Saturday", has(2028, 1, 3, ew))
        // Scotland: 1 and 2 Jan on a weekend become the next two weekdays without colliding.
        assertTrue(has(2028, 1, 3, sc)); assertTrue(has(2028, 1, 4, sc))
        // 1 Jan 2034 is a Sunday: Scotland gets Mon 2 and Tue 3.
        assertTrue(has(2034, 1, 2, sc)); assertTrue(has(2034, 1, 3, sc)); assertTrue(has(2034, 1, 2, ew)); assertFalse(has(2034, 1, 3, ew))
    }

    @Test fun everyYear2026To2035HasWeekdayOnlyHolidaysAndExpectedCounts() {
        for (year in BankHolidays.SUPPORTED_YEARS) {
            val counts = mapOf(ew to 8, sc to 9, ni to 10)
            for ((nation, count) in counts) {
                val days = BankHolidays.forCalendarYear(year, nation)
                assertEquals("$year $nation", count, days.size)
                assertTrue("$year $nation weekdays only", days.none { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY })
                assertEquals(days.size, days.toSet().size)
            }
        }
    }

    private fun monthly(
        region: UkNation, skip: Boolean, rule: PaydayRule = PaydayRule.LAST_WORKING_DAY, day: Int = 28, weekendAdjust: Boolean = true
    ) = PayslipConfig(
        frequency = PayFrequency.MONTHLY, paydayValue = day, paydayRule = rule,
        cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 0,
        weekendAdjust = weekendAdjust, bankHolidayRegion = region, skipBankHolidays = skip
    )

    private fun payday(cfg: PayslipConfig, y: Int, m: Int, d: Int): LocalDate =
        LocalDate.ofEpochDay(PayPeriods.periodContaining(date(y, m, d).toEpochDay(), cfg).payDate)

    @Test fun lastWorkingDayShiftsBeforeSummerBankHolidayByRegion() {
        // 31 Aug 2026 (Monday) is the English / Northern Irish summer bank holiday, not the Scottish one.
        assertEquals(date(2026, 8, 28), payday(monthly(ew, true), 2026, 8, 20))
        assertEquals(date(2026, 8, 28), payday(monthly(ni, true), 2026, 8, 20))
        assertEquals(date(2026, 8, 31), payday(monthly(sc, true), 2026, 8, 20))
        assertEquals("excluding bank holidays leaves it on the 31st", date(2026, 8, 31), payday(monthly(ew, false), 2026, 8, 20))
    }

    @Test fun lastWorkingDayPastWeekendAndNewYear() {
        assertEquals(date(2033, 12, 30), payday(monthly(ew, true), 2033, 12, 20)) // 31 Dec 2033 is a Saturday
        assertEquals(date(2026, 12, 31), payday(monthly(ew, true), 2026, 12, 20)) // plain Thursday
    }

    @Test fun fixedDayPaydayOnBankHolidayMovesToPrecedingWorkingDay() {
        // 3 Apr 2026 = Good Friday in every region.
        for (n in UkNation.entries) assertEquals(date(2026, 4, 2), payday(monthly(n, true, PaydayRule.FIXED_DAY, 3), 2026, 3, 30))
        // 6 Apr 2026 = Easter Monday (E&W, NI): back over the weekend and Good Friday to Thursday 2 Apr; Scotland stays.
        assertEquals(date(2026, 4, 2), payday(monthly(ew, true, PaydayRule.FIXED_DAY, 6), 2026, 4, 1))
        assertEquals(date(2026, 4, 2), payday(monthly(ni, true, PaydayRule.FIXED_DAY, 6), 2026, 4, 1))
        assertEquals(date(2026, 4, 6), payday(monthly(sc, true, PaydayRule.FIXED_DAY, 6), 2026, 4, 1))
        // Option off: the date is untouched.
        assertEquals(date(2026, 4, 6), payday(monthly(ew, false, PaydayRule.FIXED_DAY, 6), 2026, 4, 1))
    }

    @Test fun christmasPaydaysShiftToLastWorkingDayBeforeTheBreak() {
        // 26 Dec 2026 is a Saturday -> Friday 25 is Christmas -> Thursday 24.
        assertEquals(date(2026, 12, 24), payday(monthly(ew, true, PaydayRule.FIXED_DAY, 26), 2026, 12, 15))
        // 28 Dec 2026 is the substitute Boxing Day (Monday) -> back to Thursday 24.
        assertEquals(date(2026, 12, 24), payday(monthly(sc, true, PaydayRule.FIXED_DAY, 28), 2026, 12, 15))
        assertEquals(date(2026, 12, 28), payday(monthly(sc, false, PaydayRule.FIXED_DAY, 28), 2026, 12, 15))
        // 1 Jan 2027 (Friday, New Year's Day) -> Thursday 31 Dec 2026.
        assertEquals(date(2026, 12, 31), payday(monthly(ew, true, PaydayRule.FIXED_DAY, 1), 2026, 12, 20))
    }

    @Test fun weekendAdjustStillWorksWithoutBankHolidays() {
        // Saturday 28 Mar 2026 -> Friday 27 (not a bank holiday).
        assertEquals(date(2026, 3, 27), payday(monthly(ew, true, PaydayRule.FIXED_DAY, 28), 2026, 3, 20))
        // With weekend adjust off the Saturday stays.
        assertEquals(date(2026, 3, 28), payday(monthly(ew, true, PaydayRule.FIXED_DAY, 28, weekendAdjust = false), 2026, 3, 20))
    }

    @Test fun everyMonthPaydayIsAWorkingDayAcrossTheSupportedRange() {
        for (n in UkNation.entries) for (year in 2026..2034) for (month in 1..12) {
            val p = payday(monthly(n, true), year, month, 15)
            assertTrue("$n $p", BankHolidays.isWorkingDay(p, n, true))
        }
    }
}
