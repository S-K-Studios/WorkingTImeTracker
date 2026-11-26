package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.pay.PayCalculator
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.UkNation
import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.Dates
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Regression tests for defects found in the v1.5.0.0.0 engine audit. */
class EngineAuditTest {

    private val config = TaxYearConfig()
    private val rota = Rota.single(WeeklySchedule(listOf(8.0, 8.0, 8.0, 8.0, 8.0, 0.0, 0.0)))

    /**
     * Good Friday 2023 (7 Apr) belongs to tax year 2023/24 but its Mon-Sun week starts on
     * 3 Apr (tax year 2022/23). The bank-holiday lookup used only the week's first day's tax
     * year, so the holiday was missed and paid at the normal rate.
     */
    @Test
    fun autoBankHoliday_detectedWhenWeekStraddlesTaxYearStart() {
        val monday = LocalDate.of(2023, 4, 3).toEpochDay()
        val week = Dates.weekOf(monday)
        val settings = PaySettings(
            hourlyRate = 10.0, pensionScheme = PensionScheme.NONE, pensionPercent = 0.0,
            bankHolidayMultiplier = 2.0, bankHolidayNation = UkNation.ENGLAND_WALES
        )
        val goodFriday = LocalDate.of(2023, 4, 7).toEpochDay()
        val recs = listOf(DayRecord(1L, goodFriday, RecordType.WORKED.name, 8.0, confirmed = true))
        val s = SummaryEngine.weekSummary(week, recs, rota, settings, config)
        assertEquals(160.0, s.gross, 0.01) // 8h x £10 x 2.0
    }

    /** SSP is payable on qualifying (scheduled) days only — not for sickness on a rest day. */
    @Test
    fun sickOnRestDay_paysNoSsp() {
        val week = Dates.weekOf(LocalDate.of(2026, 9, 14).toEpochDay())
        val settings = PaySettings(hourlyRate = 10.0, pensionScheme = PensionScheme.NONE, pensionPercent = 0.0)
        val saturday = week.days()[5]
        val recs = listOf(DayRecord(1L, saturday, RecordType.SICK.name, 0.0, confirmed = true))
        val s = SummaryEngine.weekSummary(week, recs, rota, settings, config)
        assertEquals(0.0, s.ssp, 0.001)
        assertEquals(0.0, s.gross, 0.001)
    }

    /** The personal-allowance taper must follow annualised income on the cumulative basis. */
    @Test
    fun cumulativeTax_taperUsesAnnualisedIncome() {
        // £55,000 by week 26 is a £110,000 annual run-rate: allowance should already be tapered.
        val half = PayCalculator.cumulativeAnnualTaxDueToDate(55_000.0, 26, "1257L", config)
        val fullYear = PayCalculator.cumulativeAnnualTaxDueToDate(110_000.0, 52, "1257L", config)
        assertEquals(fullYear / 2.0, half, 0.01)
    }
}
