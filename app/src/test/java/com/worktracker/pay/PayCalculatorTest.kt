package com.worktracker.pay

import org.junit.Assert.assertEquals
import org.junit.Test

class PayCalculatorTest {

    private val config = TaxYearConfig() // 2026/27 defaults
    private val base = PaySettings(
        hourlyRate = 12.21,
        payFrequency = PayFrequency.WEEKLY,
        taxCode = "1257L",
        pensionScheme = PensionScheme.NONE,
        pensionPercent = 0.0
    )

    @Test
    fun basicRateWeekly_noPension() {
        // £500/week, code 1257L, no pension.
        val b = PayCalculator.forPeriod(500.0, base, config)
        // annual 26,000; taxable 13,430; tax 2,686/yr -> 51.65/wk
        assertEquals(51.65, b.incomeTax, 0.02)
        // NI: (500 - 241.73) * 8% = 20.66
        assertEquals(20.66, b.nationalInsurance, 0.02)
        assertEquals(0.0, b.pension, 0.001)
        assertEquals(500.0 - 51.65 - 20.66, b.takeHome, 0.03)
    }

    @Test
    fun netPayPension_reducesTaxableButNotNi() {
        val s = base.copy(pensionScheme = PensionScheme.NET_PAY_ARRANGEMENT, pensionPercent = 5.0)
        val b = PayCalculator.forPeriod(500.0, s, config)
        assertEquals(25.0, b.pension, 0.001)               // 5% of 500
        // taxable 475/wk -> annual 24,700; taxable 12,130; tax 2,426/yr -> 46.65/wk
        assertEquals(46.65, b.incomeTax, 0.02)
        // NI still on full 500 for net-pay arrangement
        assertEquals(20.66, b.nationalInsurance, 0.02)
    }

    @Test
    fun salarySacrifice_reducesBothTaxAndNi() {
        val s = base.copy(pensionScheme = PensionScheme.SALARY_SACRIFICE, pensionPercent = 5.0)
        val b = PayCalculator.forPeriod(500.0, s, config)
        // NI now on 475: (475 - 241.73) * 8% = 18.66
        assertEquals(18.66, b.nationalInsurance, 0.02)
    }

    @Test
    fun belowThresholds_noTaxNoNi() {
        val b = PayCalculator.forPeriod(200.0, base, config)
        // 200/wk -> annual 10,400 < PA; no tax. NI: below 241.73 weekly PT.
        assertEquals(0.0, b.incomeTax, 0.001)
        assertEquals(0.0, b.nationalInsurance, 0.001)
    }

    @Test
    fun higherRate_kicksInAboveThreshold() {
        // £1,200/week -> annual 62,400; into higher-rate band.
        val b = PayCalculator.forPeriod(1200.0, base, config)
        // taxable 49,830; basic 37,700*20%=7,540; higher (49,830-37,700)=12,130*40%=4,852
        // total 12,392/yr -> 238.31/wk
        assertEquals(238.31, b.incomeTax, 0.05)
        // NI: main (966.73-241.73)*8% = 58.0 + additional (1200-966.73)*2% = 4.67 -> 62.67
        assertEquals(62.67, b.nationalInsurance, 0.05)
    }

    @Test
    fun brCode_taxesEverythingAtBasicRate() {
        val s = base.copy(taxCode = "BR")
        val b = PayCalculator.forPeriod(500.0, s, config)
        assertEquals(100.0, b.incomeTax, 0.02) // 20% of 500
    }

    // --- Tax code parsing (annual figures) ---

    @Test
    fun reducedAllowanceCode_1100L() {
        // Allowance £11,000; on £20,000 income taxable £9,000 -> £1,800 tax.
        assertEquals(1800.0, PayCalculator.annualIncomeTax(20_000.0, "1100L", config), 0.01)
    }

    @Test
    fun standardCode_1257L() {
        // Allowance £12,570; taxable £7,430 -> £1,486 tax.
        assertEquals(1486.0, PayCalculator.annualIncomeTax(20_000.0, "1257L", config), 0.01)
    }

    @Test
    fun emergencyX_suffixIgnoredForAllowance() {
        // 1257LX == 1257L for the amount (X only changes to a non-cumulative basis).
        assertEquals(
            PayCalculator.annualIncomeTax(20_000.0, "1257L", config),
            PayCalculator.annualIncomeTax(20_000.0, "1257LX", config), 0.001
        )
        // The bug case: reduced allowance must survive an X suffix (and a space).
        assertEquals(1800.0, PayCalculator.annualIncomeTax(20_000.0, "1100LX", config), 0.01)
        assertEquals(1800.0, PayCalculator.annualIncomeTax(20_000.0, "1100L X", config), 0.01)
    }

    @Test
    fun kCode_addsToTaxablePay() {
        // K475 -> negative allowance £4,750 added to income; £24,750 taxable at 20% = £4,950.
        assertEquals(4950.0, PayCalculator.annualIncomeTax(20_000.0, "K475", config), 0.01)
    }

    // --- Student loan repayments ---

    @Test
    fun studentLoanPlan2_repaysAboveThreshold() {
        // £700/wk -> annual £36,400. Plan 2 threshold £28,470 -> (36,400-28,470)*9% = £713.70/yr -> £13.73/wk
        val s = base.copy(studentLoanPlan = StudentLoanPlan.PLAN_2)
        val b = PayCalculator.forPeriod(700.0, s, config)
        assertEquals(13.73, b.studentLoan, 0.02)
    }

    @Test
    fun studentLoanBelowThreshold_noRepayment() {
        // £400/wk -> annual £20,800, below every plan's threshold.
        val s = base.copy(studentLoanPlan = StudentLoanPlan.PLAN_1)
        val b = PayCalculator.forPeriod(400.0, s, config)
        assertEquals(0.0, b.studentLoan, 0.001)
    }

    @Test
    fun planAndPostgradLoan_bothApplyTogether() {
        // £700/wk -> annual £36,400.
        // Plan 1 (£26,065): (36,400-26,065)*9% = 930.15/yr -> 17.89/wk
        // Postgrad (£21,000): (36,400-21,000)*6% = 924.00/yr -> 17.77/wk
        val s = base.copy(studentLoanPlan = StudentLoanPlan.PLAN_1, hasPostgradLoan = true)
        val b = PayCalculator.forPeriod(700.0, s, config)
        assertEquals(35.66, b.studentLoan, 0.05)
        assertEquals(700.0 - b.incomeTax - b.nationalInsurance - b.studentLoan, b.takeHome, 0.01)
    }

    // --- Pension on qualifying earnings ---

    @Test
    fun qualifyingEarningsPension_bandedNotFullGross() {
        // £700/wk -> annual £36,400, within the QE band (£6,240–£50,270).
        // QE lower £120.00/wk, so pension base = 700 - 120 = 580; 5% = £29.00
        val s = base.copy(
            pensionScheme = PensionScheme.NET_PAY_ARRANGEMENT, pensionPercent = 5.0,
            pensionBasis = PensionBasis.QUALIFYING_EARNINGS
        )
        val b = PayCalculator.forPeriod(700.0, s, config)
        assertEquals(29.00, b.pension, 0.05)
    }

    @Test
    fun qualifyingEarningsPension_belowLowerBand_noPension() {
        // £100/wk is below the £120.00/wk QE lower band -> no pensionable pay.
        val s = base.copy(
            pensionScheme = PensionScheme.NET_PAY_ARRANGEMENT, pensionPercent = 5.0,
            pensionBasis = PensionBasis.QUALIFYING_EARNINGS
        )
        val b = PayCalculator.forPeriod(100.0, s, config)
        assertEquals(0.0, b.pension, 0.001)
    }

    // --- Cumulative PAYE ---

    @Test
    fun cumulative_steadyEarnings_matchesPeriodBasis() {
        // £500/wk every week, no pension: cumulative and period bases should agree once the
        // cumulative allowance/bands have caught up (both are exactly N/52 of the annual figures
        // at week N, so for perfectly steady pay they always match).
        var cumulativeBefore = 0.0
        var lastCumulativeTax = 0.0
        for (week in 1..4) {
            val b = PayCalculator.forPeriodCumulative(500.0, cumulativeBefore, week, base, config)
            lastCumulativeTax = b.incomeTax
            cumulativeBefore += PayCalculator.taxablePayFor(500.0, 0.0, base)
        }
        val periodBasis = PayCalculator.forPeriod(500.0, base, config)
        assertEquals(periodBasis.incomeTax, lastCumulativeTax, 0.05)
    }

    @Test
    fun cumulative_quietWeekAfterBusyWeek_canRefund() {
        // Week 1: £1,200 (pushes into higher rate at week 1's tiny pro-rated bands).
        // Week 2: a much quieter £50 — the now-wider cumulative bands mean tax due to date
        // barely grows, so this week's tax comes out negative (a refund), never a further charge.
        val week1 = PayCalculator.forPeriodCumulative(1200.0, 0.0, 1, base, config)
        assertEquals(true, week1.incomeTax > 0.0)
        val cumulativeAfterWeek1 = PayCalculator.taxablePayFor(1200.0, 0.0, base)
        val week2 = PayCalculator.forPeriodCumulative(50.0, cumulativeAfterWeek1, 2, base, config)
        assertEquals(true, week2.incomeTax < 0.0)
    }

    @Test
    fun cumulative_beforeTaxYearStarts_noTaxDue() {
        assertEquals(0.0, PayCalculator.cumulativeAnnualTaxDueToDate(50_000.0, 0, "1257L", config), 0.001)
    }
}
