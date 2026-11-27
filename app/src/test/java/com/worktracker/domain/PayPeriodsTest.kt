package com.worktracker.domain

import com.worktracker.pay.PayFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayPeriodsTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private fun date(e: Long) = LocalDate.ofEpochDay(e)

    private val monthly25 = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 28, cutOffValue = 25)

    @Test
    fun monthlyPeriodRunsFromDayAfterPreviousCutOff() {
        val p = PayPeriods.periodContaining(d(2026, 3, 10), monthly25)
        assertEquals(LocalDate.of(2026, 2, 26), date(p.start))
        assertEquals(LocalDate.of(2026, 3, 25), date(p.endInclusive))
        assertEquals(LocalDate.of(2026, 3, 28), date(p.payDate))
    }

    @Test
    fun dayAfterCutOffBelongsToNextPeriod() {
        val p = PayPeriods.periodContaining(d(2026, 3, 26), monthly25)
        assertEquals(LocalDate.of(2026, 3, 26), date(p.start))
        assertEquals(LocalDate.of(2026, 4, 25), date(p.endInclusive))
    }

    @Test
    fun cutOff31ClampsToMonthEndInShortMonthsAndLeapYears() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 5, cutOffValue = 31)
        val feb = PayPeriods.periodContaining(d(2026, 2, 14), cfg)
        assertEquals(LocalDate.of(2026, 2, 28), date(feb.endInclusive))
        assertEquals(LocalDate.of(2026, 2, 1), date(feb.start))
        assertEquals(LocalDate.of(2026, 3, 5), date(feb.payDate)) // payday after cut-off, next month
        val leap = PayPeriods.periodContaining(d(2028, 2, 14), cfg)
        assertEquals(LocalDate.of(2028, 2, 29), date(leap.endInclusive))
        val apr = PayPeriods.periodContaining(d(2026, 4, 30), cfg)
        assertEquals(LocalDate.of(2026, 4, 30), date(apr.endInclusive))
    }

    @Test
    fun paydayClampedWhenMonthIsShort() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 31, cutOffValue = 20)
        val p = PayPeriods.periodContaining(d(2026, 2, 10), cfg) // ends 20 Feb, payday 31 -> 28 Feb
        assertEquals(LocalDate.of(2026, 2, 28), date(p.payDate))
    }

    @Test
    fun periodsAcrossYearBoundaryAreContiguousAndNeverOverlap() {
        var p = PayPeriods.periodContaining(d(2025, 12, 1), monthly25)
        repeat(14) {
            val n = PayPeriods.next(p, monthly25)
            assertEquals(p.endInclusive + 1, n.start)
            assertTrue(n.days in 28..31)
            assertEquals(p, PayPeriods.previous(n, monthly25))
            p = n
        }
    }

    @Test
    fun weeklyPeriodIsSevenDaysEndingOnCutOffWeekday() {
        val cfg = PayslipConfig(PayFrequency.WEEKLY, paydayValue = 5, cutOffValue = 7) // Fri payday, Sun cut-off
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg) // a Friday
        assertEquals(7, p.days)
        assertEquals(java.time.DayOfWeek.SUNDAY, date(p.endInclusive).dayOfWeek)
        assertEquals(java.time.DayOfWeek.FRIDAY, date(p.payDate).dayOfWeek)
        assertTrue(p.payDate > p.endInclusive)
    }

    @Test
    fun unsetValuesFallBackToDefaults() {
        val w = PayslipConfig()
        assertEquals(5, w.payday); assertEquals(7, w.cutOff)
        val m = PayslipConfig(PayFrequency.MONTHLY)
        assertEquals(28, m.payday); assertEquals(31, m.cutOff)
        PayPeriods.periodContaining(d(2026, 1, 31), m) // must not throw
    }

    @Test
    fun outOfRangeValuesAreCoercedNotCrashing() {
        val cfg = PayslipConfig(PayFrequency.WEEKLY, paydayValue = 99, cutOffValue = 99)
        PayPeriods.periodContaining(d(2026, 6, 1), cfg)
        val m = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 99, cutOffValue = 99)
        PayPeriods.periodContaining(d(2026, 6, 1), m)
    }
}
