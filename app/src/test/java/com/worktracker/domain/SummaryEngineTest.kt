package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.pay.PayCalculator
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxBasis
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.UkNation
import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryEngineTest {

    private val config = TaxYearConfig()
    private val settings = PaySettings(hourlyRate = 10.0, pensionScheme = PensionScheme.NONE, pensionPercent = 0.0)
    private val schedule = WeeklySchedule(listOf(8.0, 8.0, 8.0, 8.0, 8.0, 0.0, 0.0)) // 40h Mon-Fri
    private val rota = Rota.single(schedule)
    private val week = Dates.weekOf(Dates.today())
    private val days = week.days() // Mon..Sun epoch-days

    private fun worked(i: Int, h: Double = 8.0) =
        DayRecord(1L, days[i], RecordType.WORKED.name, h, confirmed = true)

    @Test
    fun fiveWorkedDays_grossMatchesRateTimesHours() {
        val recs = (0..4).map { worked(it) }
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(40.0, s.workedHours, 0.001)
        assertEquals(0.0, s.pendingHours, 0.001)
        assertEquals(PayCalculator.forPeriod(400.0, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun noRecords_allPendingNoPay() {
        val s = SummaryEngine.weekSummary(week, emptyList(), rota,settings, config)
        assertEquals(0.0, s.workedHours, 0.001)
        assertEquals(40.0, s.pendingHours, 0.001) // 5 x 8h expected, unconfirmed
        assertEquals(0.0, s.gross, 0.001)
    }

    @Test
    fun annualLeave_paidAtNormalRate() {
        val recs = (0..3).map { worked(it) } +
            DayRecord(1L, days[4], RecordType.ANNUAL_LEAVE.name, 8.0, confirmed = true)
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(32.0, s.workedHours, 0.001)
        assertEquals(8.0, s.annualLeaveHours, 0.001)
        // Leave paid same as work: gross still equals a full 40h at £10.
        assertEquals(PayCalculator.forPeriod(400.0, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun overtime_paysMultiplierBeyondScheduledHours() {
        // 10h worked on an 8h scheduled day, overtime x1.5, £10/h.
        val ot = settings.copy(overtimeMultiplier = 1.5)
        val recs = listOf(DayRecord(1L, days[0], RecordType.WORKED.name, 10.0, confirmed = true))
        val s = SummaryEngine.weekSummary(week, recs, rota,ot, config)
        // 8*10 + 2*10*1.5 = 110
        assertEquals(PayCalculator.forPeriod(110.0, ot, config).gross, s.gross, 0.01)
    }

    @Test
    fun bankHoliday_paidAtNormalRateNotCountedAsLeave() {
        val recs = listOf(DayRecord(1L, days[0], RecordType.BANK_HOLIDAY.name, 8.0, confirmed = true))
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(8.0, s.bankHolidayHours, 0.001)
        assertEquals(0.0, s.annualLeaveHours, 0.001)
        assertEquals(PayCalculator.forPeriod(80.0, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun induction_paidAtNormalRate() {
        val recs = listOf(DayRecord(1L, days[0], RecordType.INDUCTION.name, 8.0, confirmed = true))
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(8.0, s.inductionHours, 0.001)
        assertEquals(PayCalculator.forPeriod(80.0, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun unpaidBreak_reducesPaidHoursAndGross() {
        // 8h worked with a 30-minute unpaid break -> 7.5 paid hours at £10 = £75.
        val recs = listOf(DayRecord(1L, days[0], RecordType.WORKED.name, 8.0, confirmed = true, breakMinutes = 30))
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(7.5, s.workedHours, 0.001)
        assertEquals(PayCalculator.forPeriod(75.0, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun workStartDate_excludesEarlierDays() {
        // Start on Wednesday: Mon/Tue are not pre-filled (no expectation, not pending).
        val s = SummaryEngine.weekSummary(week, emptyList(), rota,settings.copy(workStartEpochDay = days[2]), config)
        assertEquals(24.0, s.expectedHours, 0.001) // Wed/Thu/Fri only
        assertEquals(24.0, s.pendingHours, 0.001)
    }

    @Test
    fun sickDay_paysStatutorySickPay() {
        val recs = (0..3).map { worked(it) } +
            DayRecord(1L, days[4], RecordType.SICK.name, 8.0, confirmed = true)
        val s = SummaryEngine.weekSummary(week, recs, rota,settings, config)
        assertEquals(1, s.sickDays)
        // AWE = 40h * £10 = £400; 80% = £320; min(£123.25, £320) = £123.25; /5 working days = £24.65
        assertEquals(24.65, s.ssp, 0.01)
        // Gross = 32h worked (£320) + SSP (£24.65)
        assertEquals(PayCalculator.forPeriod(344.65, settings, config).gross, s.gross, 0.01)
    }

    @Test
    fun bankHolidayNation_appliesPremiumToWorkedDayFallingOnActualBankHoliday() {
        // Christmas Day 2026 is a Friday — a normal weekday, so this only tests the bank-holiday
        // auto-detect logic, not the weekend one.
        val christmasWeekMonday = LocalDate.of(2026, 12, 21).toEpochDay() // Mon 21 Dec 2026
        val christmasWeek = DayRange(christmasWeekMonday, christmasWeekMonday + 7)
        val christmasDay = LocalDate.of(2026, 12, 25).toEpochDay()
        val shiftSettings = settings.copy(bankHolidayMultiplier = 1.5, bankHolidayNation = UkNation.ENGLAND_WALES)
        val recs = christmasWeek.days().take(5).map { day -> // Mon-Fri, 8h each including Christmas Day
            DayRecord(1L, day, RecordType.WORKED.name, 8.0, confirmed = true)
        }
        val result = SummaryEngine.weekSummary(christmasWeek, recs, rota, shiftSettings, config)
        // 4 normal weekdays * 8h * £10 = 320, plus Christmas Day 8h * £10 * 1.5 = 120. Total 440.
        assertTrue(recs.any { it.epochDay == christmasDay })
        assertEquals(PayCalculator.forPeriod(440.0, shiftSettings, config).gross, result.gross, 0.01)
    }

    @Test
    fun bankHolidayNation_off_leavesWorkedDaysAtWeekdayOrWeekendRateOnly() {
        val christmasWeekMonday = LocalDate.of(2026, 12, 21).toEpochDay()
        val christmasWeek = DayRange(christmasWeekMonday, christmasWeekMonday + 7)
        val shiftSettings = settings.copy(bankHolidayMultiplier = 1.5) // bankHolidayNation left null (off)
        val recs = christmasWeek.days().take(5).map { day ->
            DayRecord(1L, day, RecordType.WORKED.name, 8.0, confirmed = true)
        }
        val result = SummaryEngine.weekSummary(christmasWeek, recs, rota, shiftSettings, config)
        // No auto-detection -> all 5 weekdays at the normal rate: 5*8*10 = 400.
        assertEquals(PayCalculator.forPeriod(400.0, shiftSettings, config).gross, result.gross, 0.01)
    }

    @Test
    fun weekendMultiplier_appliesToSaturdaySundayHoursOnly() {
        // Sat/Sun scheduled 8h each at £10/h, weekend x1.5; weekday untouched.
        val weekendSchedule = WeeklySchedule(listOf(8.0, 0.0, 0.0, 0.0, 0.0, 8.0, 8.0))
        val weekendRota = Rota.single(weekendSchedule)
        val s = settings.copy(weekendMultiplier = 1.5)
        val recs = listOf(
            DayRecord(1L, days[0], RecordType.WORKED.name, 8.0, confirmed = true), // Monday
            DayRecord(1L, days[5], RecordType.WORKED.name, 8.0, confirmed = true), // Saturday
            DayRecord(1L, days[6], RecordType.WORKED.name, 8.0, confirmed = true)  // Sunday
        )
        val result = SummaryEngine.weekSummary(week, recs, weekendRota, s, config)
        // Mon: 8*10=80. Sat+Sun: 16*10*1.5=240. Total 320.
        assertEquals(PayCalculator.forPeriod(320.0, s, config).gross, result.gross, 0.01)
    }

    @Test
    fun bankHolidayMultiplier_appliesOnTopOfNormalRate() {
        val s = settings.copy(bankHolidayMultiplier = 1.5)
        val recs = listOf(DayRecord(1L, days[0], RecordType.BANK_HOLIDAY.name, 8.0, confirmed = true))
        val result = SummaryEngine.weekSummary(week, recs, rota, s, config)
        // 8h * £10 * 1.5 = £120.
        assertEquals(PayCalculator.forPeriod(120.0, s, config).gross, result.gross, 0.01)
    }

    @Test
    fun cumulativeBasis_reflectsAnUnusuallyHighEarningPriorWeek() {
        val configSet = TaxConfigSet(listOf(config))
        val cumulativeSettings = settings.copy(taxBasis = TaxBasis.CUMULATIVE)
        // Anchor to the tax year's own first two weeks (not "today") so the result doesn't
        // depend on how far into the tax year the test happens to run.
        val taxYearStart = java.time.LocalDate.of(config.taxYearStart, 4, 6).toEpochDay()
        val week1Start = Dates.weekOf(taxYearStart).startEpochDay
        val week1Days = DayRange(week1Start, week1Start + 7).days()
        val week2 = DayRange(week1Start + 7, week1Start + 14)

        // Week 1: an unusually high-earning week (rate override £100/h, 40h).
        val busyRecords = (0..4).map {
            DayRecord(1L, week1Days[it], RecordType.WORKED.name, 8.0, confirmed = true, rateOverride = 100.0)
        }
        // Week 2: a normal £10/h week.
        val quietRecords = (0..4).map { i -> DayRecord(1L, week2.days()[i], RecordType.WORKED.name, 8.0, confirmed = true) }
        val allRecords = busyRecords + quietRecords

        val cumulative = SummaryEngine.weekSummary(week2, allRecords, rota, cumulativeSettings, config, configSet)
        // Same data, but no configSet supplied -> falls back to evaluating week 2 in isolation.
        val periodOnly = SummaryEngine.weekSummary(week2, allRecords, rota, cumulativeSettings, config, null)

        // Week 1 already used up most of the year's (tiny, two-week-in) allowance/bands in the
        // cumulative ledger, so week 2's cumulative tax should come out well below (here,
        // negative — a refund) what taxing week 2 alone would produce.
        assertTrue(cumulative.incomeTax < periodOnly.incomeTax)
    }

    @Test
    fun twoWeekRota_alternatesExpectedHoursByWeek() {
        val weekA = WeeklySchedule(listOf(8.0, 8.0, 8.0, 8.0, 8.0, 0.0, 0.0)) // 40h
        val weekB = WeeklySchedule(listOf(4.0, 4.0, 4.0, 4.0, 4.0, 0.0, 0.0)) // 20h
        val rota2 = Rota(listOf(weekA, weekB), anchorEpochDay = week.startEpochDay)

        val sameWeek = SummaryEngine.weekSummary(week, emptyList(), rota2, settings, config)
        assertEquals(40.0, sameWeek.expectedHours, 0.001)

        val nextWeek = Dates.weekOffset(week.startEpochDay + 7, 0)
        val alternateWeek = SummaryEngine.weekSummary(nextWeek, emptyList(), rota2, settings, config)
        assertEquals(20.0, alternateWeek.expectedHours, 0.001)

        val weekAfterThat = Dates.weekOffset(week.startEpochDay + 14, 0)
        val backToA = SummaryEngine.weekSummary(weekAfterThat, emptyList(), rota2, settings, config)
        assertEquals(40.0, backToA.expectedHours, 0.001)
    }
}
