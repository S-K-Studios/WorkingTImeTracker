package com.worktracker.domain

import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayslipCountdownTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private val weekly = PayslipConfig() // Friday payday, Sunday cut-off

    @Test
    fun countsDaysUntilTheCutOffAndNamesTheDates() {
        val c = PayslipCountdown.of(d(2026, 11, 27), weekly) // Friday
        assertEquals(2, c.daysUntilCutOff)
        assertEquals("Cut-off in 2 days", c.headline)
        assertEquals(d(2026, 11, 29), c.cutOffDate)   // Sunday
        assertEquals(d(2026, 12, 4), c.payDate)       // next Friday
        assertEquals("Sun 29 Nov cut-off · paid Fri 4 Dec", c.detail)
        assertFalse(c.urgent)
        assertEquals("Today's hours count towards this payslip.", c.reassurance)
    }

    @Test
    fun tomorrowAndTodayAreCalledOutAndMarkedUrgent() {
        val sat = PayslipCountdown.of(d(2026, 11, 28), weekly)
        assertEquals(1, sat.daysUntilCutOff); assertEquals("Cut-off tomorrow", sat.headline); assertTrue(sat.urgent)
        val sun = PayslipCountdown.of(d(2026, 11, 29), weekly)
        assertEquals(0, sun.daysUntilCutOff); assertEquals("Cut-off today", sun.headline); assertTrue(sun.urgent)
        assertEquals("Last chance to confirm hours for this payslip.", sun.reassurance)
    }

    @Test
    fun theDayAfterCutOffStartsTheNextPayslipSoTheCountdownResets() {
        val mon = PayslipCountdown.of(d(2026, 11, 30), weekly)
        assertEquals(6, mon.daysUntilCutOff)
        assertEquals(d(2026, 12, 6), mon.cutOffDate)
        assertEquals(d(2026, 12, 11), mon.payDate)
    }

    @Test
    fun monthlyCountdownClampsToShortMonthEnds() {
        val cfg = PayslipConfig(PayFrequency.MONTHLY, paydayValue = 5, cutOffValue = 31)
        val c = PayslipCountdown.of(d(2026, 2, 20), cfg)
        assertEquals(d(2026, 2, 28), c.cutOffDate)     // 31 clamps to 28 Feb
        assertEquals(8, c.daysUntilCutOff)
        val leap = PayslipCountdown.of(d(2028, 2, 20), cfg)
        assertEquals(d(2028, 2, 29), leap.cutOffDate)
    }

    @Test
    fun offsetCutOffsCountDownToPaydayMinusOffset() {
        val twoWeeks = PayslipConfig(PayFrequency.FORTNIGHTLY, cycleAnchorEpochDay = d(2026, 12, 4),
            cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14)
        val c = PayslipCountdown.of(d(2026, 11, 27), twoWeeks)
        assertEquals(d(2026, 12, 4), c.cutOffDate)     // payday 18 Dec minus 14 days
        assertEquals(7, c.daysUntilCutOff)
        val none = PayslipConfig(PayFrequency.WEEKLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 0)
        val onPayday = PayslipCountdown.of(d(2026, 11, 27), none) // Friday = payday = cut-off
        assertEquals(0, onPayday.daysUntilCutOff); assertEquals(onPayday.cutOffDate, onPayday.payDate)
    }

    @Test
    fun countdownIsNeverNegativeForAnyDayAcrossCadences() {
        val cfgs = listOf(
            weekly, PayslipConfig(PayFrequency.FOUR_WEEKLY),
            PayslipConfig(PayFrequency.MONTHLY, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 7)
        )
        cfgs.forEach { cfg ->
            var day = d(2026, 1, 1)
            repeat(366) {
                val c = PayslipCountdown.of(day, cfg)
                assertTrue(c.daysUntilCutOff >= 0)
                assertEquals((c.cutOffDate - day).toInt(), c.daysUntilCutOff)
                day++
            }
        }
    }
}
