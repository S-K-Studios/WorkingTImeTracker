package com.worktracker.domain

import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaydayRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PayPeriodsTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private fun date(e: Long) = LocalDate.ofEpochDay(e)

    private val monthly25 = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 28, cutOffValue = 25)

    // ---- monthly, fixed cut-off date ----

    @Test
    fun monthlyPeriodRunsFromDayAfterPreviousCutOff() {
        val p = PayPeriods.periodContaining(d(2026, 3, 10), monthly25)
        assertEquals(LocalDate.of(2026, 2, 26), date(p.start))
        assertEquals(LocalDate.of(2026, 3, 25), date(p.endInclusive))
        // 28 Mar 2026 is a Saturday: paid on the Friday before.
        assertEquals(LocalDate.of(2026, 3, 27), date(p.payDate))
    }

    @Test
    fun weekendAdjustCanBeTurnedOff() {
        val p = PayPeriods.periodContaining(d(2026, 3, 10), monthly25.copy(weekendAdjust = false))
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
        assertEquals(LocalDate.of(2026, 3, 5), date(feb.payDate))
        val leap = PayPeriods.periodContaining(d(2028, 2, 14), cfg)
        assertEquals(LocalDate.of(2028, 2, 29), date(leap.endInclusive))
        val apr = PayPeriods.periodContaining(d(2026, 4, 30), cfg)
        assertEquals(LocalDate.of(2026, 4, 30), date(apr.endInclusive))
    }

    @Test
    fun monthlyPaydayClampedWhenMonthIsShort() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 31, cutOffValue = 20, weekendAdjust = false)
        val p = PayPeriods.periodContaining(d(2026, 2, 10), cfg) // ends 20 Feb, payday 31 -> 28 Feb
        assertEquals(LocalDate.of(2026, 2, 28), date(p.payDate))
    }

    @Test
    fun monthlyPeriodsAcrossYearBoundaryAreContiguousAndNeverOverlap() {
        var p = PayPeriods.periodContaining(d(2025, 12, 1), monthly25)
        repeat(14) {
            val n = PayPeriods.next(p, monthly25)
            assertEquals(p.endInclusive + 1, n.start)
            assertTrue(n.days in 28..31)
            assertEquals(p, PayPeriods.previous(n, monthly25))
            p = n
        }
    }

    // ---- monthly, last working day ----

    @Test
    fun lastWorkingDayMovesBackFromWeekendMonthEnds() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayRule = PaydayRule.LAST_WORKING_DAY,
            cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 0)
        // 31 Jan 2026 is a Saturday -> Friday 30 Jan; 28 Feb 2026 is a Saturday -> Friday 27 Feb;
        // 30 Apr 2026 is a Thursday -> itself.
        assertEquals(LocalDate.of(2026, 1, 30), date(PayPeriods.periodContaining(d(2026, 1, 15), cfg).payDate))
        assertEquals(LocalDate.of(2026, 2, 27), date(PayPeriods.periodContaining(d(2026, 2, 15), cfg).payDate))
        assertEquals(LocalDate.of(2026, 4, 30), date(PayPeriods.periodContaining(d(2026, 4, 15), cfg).payDate))
    }

    // ---- weekly / bi-weekly / 4-weekly ----

    @Test
    fun weeklyPeriodIsSevenDaysEndingOnCutOffWeekday() {
        val cfg = PayslipConfig(PayFrequency.WEEKLY, paydayValue = 5, cutOffValue = 7) // Fri payday, Sun cut-off
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg) // a Friday
        assertEquals(7, p.days)
        assertEquals(DayOfWeek.SUNDAY, date(p.endInclusive).dayOfWeek)
        assertEquals(DayOfWeek.FRIDAY, date(p.payDate).dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 23), date(p.start))
        assertEquals(LocalDate.of(2026, 12, 4), date(p.payDate))
    }

    @Test
    fun fortnightlyPeriodIs14DaysAndAlignsToTheAnchorPayday() {
        val anchor = d(2026, 12, 4) // a Friday payday
        val cfg = PayslipConfig(PayFrequency.FORTNIGHTLY, cutOffValue = 7, cycleAnchorEpochDay = anchor)
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg)
        assertEquals(14, p.days)
        assertEquals(LocalDate.of(2026, 12, 4), date(p.payDate))
        assertEquals(LocalDate.of(2026, 11, 29), date(p.endInclusive)) // Sunday cut-off before payday
        // The following period is paid exactly 14 days later and is contiguous.
        val n = PayPeriods.next(p, cfg)
        assertEquals(p.payDate + 14, n.payDate)
        assertEquals(p.endInclusive + 1, n.start)
    }

    @Test
    fun fourWeeklyPeriodIs28DaysAndPaydaysRepeatEvery28Days() {
        val cfg = PayslipConfig(PayFrequency.FOUR_WEEKLY, cycleAnchorEpochDay = d(2026, 12, 4), cutOffValue = 7)
        var p = PayPeriods.periodContaining(d(2026, 11, 1), cfg)
        repeat(6) {
            assertEquals(28, p.days)
            assertEquals(DayOfWeek.FRIDAY, date(p.payDate).dayOfWeek)
            val n = PayPeriods.next(p, cfg)
            assertEquals(28L, n.payDate - p.payDate)
            assertEquals(p.endInclusive + 1, n.start)
            p = n
        }
    }

    // ---- customizable cut-off offsets ----

    @Test
    fun cutOffOneWeekBeforePayday() {
        val cfg = PayslipConfig(PayFrequency.WEEKLY, paydayValue = 5, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 7)
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg)
        assertEquals(p.payDate - 7, p.endInclusive)     // cut-off exactly 7 days before payday
        assertEquals(7, p.days)
        assertTrue(d(2026, 11, 27) in p.start..p.endInclusive)
    }

    @Test
    fun cutOffTwoWeeksBeforePaydayOnAFortnightlyCycle() {
        val cfg = PayslipConfig(PayFrequency.FORTNIGHTLY, cycleAnchorEpochDay = d(2026, 12, 4),
            cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14)
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg)
        assertEquals(p.payDate - 14, p.endInclusive)
        assertEquals(14, p.days)
        assertTrue(d(2026, 11, 27) in p.start..p.endInclusive)
        assertEquals(LocalDate.of(2026, 12, 18), date(p.payDate)) // cut-off 4 Dec is paid 14 days on
    }

    @Test
    fun noOffsetMeansCutOffIsPaydayItself() {
        val cfg = PayslipConfig(PayFrequency.WEEKLY, paydayValue = 5, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 0)
        val p = PayPeriods.periodContaining(d(2026, 11, 27), cfg) // Friday payday itself
        assertEquals(p.payDate, p.endInclusive)
        assertEquals(LocalDate.of(2026, 11, 27), date(p.payDate))
        assertEquals(LocalDate.of(2026, 11, 21), date(p.start))
    }

    @Test
    fun customDaysBeforePaydayOnMonthlyPay() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 28, paydayRule = PaydayRule.FIXED_DAY,
            cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 10, weekendAdjust = false)
        val p = PayPeriods.periodContaining(d(2026, 4, 10), cfg) // payday 28 Apr, cut-off 18 Apr
        assertEquals(LocalDate.of(2026, 4, 28), date(p.payDate))
        assertEquals(LocalDate.of(2026, 4, 18), date(p.endInclusive))
        val after = PayPeriods.periodContaining(d(2026, 4, 20), cfg) // after the cut-off -> next pay run
        assertEquals(LocalDate.of(2026, 5, 28), date(after.payDate))
    }

    @Test
    fun everyDayBelongsToExactlyOnePeriodForEveryCadenceAndOffset() {
        val cfgs = listOf(
            PayslipConfig(PayFrequency.WEEKLY),
            PayslipConfig(PayFrequency.FORTNIGHTLY, cycleAnchorEpochDay = d(2026, 12, 4), cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14),
            PayslipConfig(PayFrequency.FOUR_WEEKLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 7),
            PayslipConfig(PayFrequency.MONTHLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14),
            PayslipConfig(PayFrequency.MONTHLY, paydayRule = PaydayRule.LAST_WORKING_DAY, cutOffValue = 20)
        )
        cfgs.forEach { cfg ->
            var day = d(2026, 1, 1)
            repeat(400) {
                val p = PayPeriods.periodContaining(day, cfg)
                assertTrue("$cfg day ${date(day)} not in ${date(p.start)}..${date(p.endInclusive)}", day in p.start..p.endInclusive)
                assertEquals(p, PayPeriods.periodContaining(p.start, cfg))
                assertEquals(p, PayPeriods.periodContaining(p.endInclusive, cfg))
                assertTrue(p.payDate >= p.endInclusive || cfg.cutOffRule == CutOffRule.FIXED_DATE)
                day++
            }
        }
    }

    @Test
    fun unsetValuesFallBackToDefaultsAndOutOfRangeNeverCrashes() {
        val w = PayslipConfig()
        assertEquals(5, w.payday); assertEquals(7, w.cutOff)
        val m = PayslipConfig(PayFrequency.MONTHLY)
        assertEquals(28, m.payday); assertEquals(31, m.cutOff)
        PayPeriods.periodContaining(d(2026, 1, 31), m)
        PayPeriods.periodContaining(d(2026, 6, 1), PayslipConfig(PayFrequency.WEEKLY, paydayValue = 99, cutOffValue = 99))
        PayPeriods.periodContaining(d(2026, 6, 1), PayslipConfig(PayFrequency.MONTHLY, paydayValue = 99, cutOffValue = 99))
        PayPeriods.periodContaining(d(2026, 6, 1), PayslipConfig(PayFrequency.FOUR_WEEKLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 9999))
    }

    @Test
    fun summaryDescribesCadencePaydayAndCutOff() {
        assertEquals("Weekly · paid Fridays · cut-off Sundays", PayslipConfig().summary())
        assertEquals("Bi-weekly (fortnightly) · paid Fridays · cut-off 2 weeks before payday",
            PayslipConfig(PayFrequency.FORTNIGHTLY, cycleAnchorEpochDay = d(2026, 12, 4),
                cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14).summary())
        assertEquals("Monthly · paid last working day · cut-off on payday",
            PayslipConfig(PayFrequency.MONTHLY, paydayRule = PaydayRule.LAST_WORKING_DAY,
                cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY).summary())
        assertEquals("Every 4 weeks · paid Fridays · cut-off 1 week before payday",
            PayslipConfig(PayFrequency.FOUR_WEEKLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 7).summary())
    }
}
