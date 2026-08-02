package com.worktracker.pay

import kotlin.math.max
import kotlin.math.min

/**
 * Breakdown of a single pay period. All figures in pounds.
 *
 * IMPORTANT: these are ESTIMATES. Real PAYE depends on your employer's operated tax code,
 * cumulative year-to-date position, and other income the app cannot see. This uses the
 * non-cumulative ("period 1" / annualise-this-period) basis, which is transparent and
 * accurate for steady earnings but will differ from a real payslip when hours vary a lot
 * week to week.
 */
data class PayBreakdown(
    val gross: Double,
    val pension: Double,
    val incomeTax: Double,
    val nationalInsurance: Double,
    val studentLoan: Double = 0.0
) {
    val takeHome: Double get() = gross - incomeTax - nationalInsurance - pension - studentLoan
    val totalDeductions: Double get() = incomeTax + nationalInsurance + pension + studentLoan
}

object PayCalculator {

    /**
     * Compute deductions for ONE pay period given its gross pay.
     * Uses the non-cumulative basis: annualise this period, tax it, divide back.
     */
    fun forPeriod(
        gross: Double,
        settings: PaySettings,
        config: TaxYearConfig
    ): PayBreakdown {
        if (gross <= 0.0) return PayBreakdown(0.0, 0.0, 0.0, 0.0, 0.0)

        val periods = settings.payFrequency.periodsPerYear
        val pensionBase = when (settings.pensionBasis) {
            PensionBasis.GROSS -> gross
            PensionBasis.QUALIFYING_EARNINGS -> {
                val lower = config.qualifyingEarningsLower / periods
                val upper = config.qualifyingEarningsUpper / periods
                (min(gross, upper) - lower).coerceAtLeast(0.0)
            }
        }
        val pension = when (settings.pensionScheme) {
            PensionScheme.NONE -> 0.0
            else -> pensionBase * (settings.pensionPercent / 100.0)
        }

        val taxablePay = when (settings.pensionScheme) {
            PensionScheme.NET_PAY_ARRANGEMENT, PensionScheme.SALARY_SACRIFICE -> gross - pension
            else -> gross
        }
        val niablePay = when (settings.pensionScheme) {
            PensionScheme.SALARY_SACRIFICE -> gross - pension
            else -> gross
        }

        val incomeTax = incomeTaxForPeriod(taxablePay, periods, settings.taxCode, config)
        val ni = niForPeriod(niablePay, periods, config)
        val studentLoan = studentLoanForPeriod(niablePay, periods, settings, config)

        return PayBreakdown(
            gross = round2(gross),
            pension = round2(pension),
            incomeTax = round2(incomeTax),
            nationalInsurance = round2(ni),
            studentLoan = round2(studentLoan)
        )
    }

    // --- Income Tax ---

    private fun incomeTaxForPeriod(
        periodTaxablePay: Double,
        periods: Int,
        taxCode: String,
        config: TaxYearConfig
    ): Double {
        val annual = periodTaxablePay * periods
        return annualIncomeTax(annual, taxCode, config) / periods
    }

    /** Annual Income Tax for a given taxable income, honouring common tax codes. */
    fun annualIncomeTax(income: Double, taxCode: String, config: TaxYearConfig): Double {
        if (income <= 0.0) return 0.0
        var code = taxCode.trim().uppercase().replace(" ", "")
        // Emergency / non-cumulative markers (X, W1, M1) don't change the allowance or bands;
        // this engine already works on a non-cumulative (period) basis, so just strip them.
        for (marker in listOf("W1M1", "M1", "W1", "X")) {
            if (code.endsWith(marker)) { code = code.dropLast(marker.length); break }
        }
        // Regional prefix: S = Scotland, C = Wales. Allowance is read the same way; note that
        // Scottish band differences are not modelled (see README limitation).
        val core = code.trimStart('S', 'C')

        // Whole-income flat-rate codes.
        when (core) {
            "NT" -> return 0.0
            "BR" -> return income * config.basicRate
            "D0" -> return income * config.higherRate
            "D1" -> return income * config.additionalRate
        }

        val allowance = allowanceForCode(core, income, config)
        // K codes carry a negative allowance (added to taxable income).
        val taxable = max(0.0, income - allowance)
        if (taxable <= 0.0) return 0.0

        val basicBand = config.basicRateLimit
        val higherBandUpper = max(0.0, config.additionalRateThreshold - allowance) // taxable terms

        val atBasic = min(taxable, basicBand)
        val higherWidth = max(0.0, higherBandUpper - basicBand)
        val atHigher = min(max(0.0, taxable - basicBand), higherWidth)
        val atAdditional = max(0.0, taxable - basicBand - higherWidth)

        return atBasic * config.basicRate +
            atHigher * config.higherRate +
            atAdditional * config.additionalRate
    }

    /** [core] has already had spaces, emergency markers and any S/C region prefix removed. */
    private fun allowanceForCode(core: String, income: Double, config: TaxYearConfig): Double {
        val base: Double = when {
            core == "0T" -> 0.0
            // K codes add to taxable pay: the number is a negative allowance.
            core.startsWith("K") -> {
                val n = core.drop(1).filter { it.isDigit() }.toIntOrNull() ?: 0
                return -(n * 10.0) // no taper on K codes here
            }
            else -> {
                // Suffix codes (L, M, N, T, …): allowance = the number × 10.
                val digits = core.filter { it.isDigit() }
                if (digits.isNotEmpty()) digits.toInt() * 10.0 else config.personalAllowance
            }
        }
        return applyTaper(base, income, config)
    }

    /** Personal allowance tapers £1 for every £2 of income above the taper threshold. */
    private fun applyTaper(allowance: Double, income: Double, config: TaxYearConfig): Double {
        if (income <= config.allowanceTaperThreshold) return allowance
        val reduction = (income - config.allowanceTaperThreshold) / 2.0
        return max(0.0, allowance - reduction)
    }

    // --- National Insurance (per period, not cumulative) ---

    private fun niForPeriod(niablePay: Double, periods: Int, config: TaxYearConfig): Double {
        if (niablePay <= 0.0) return 0.0
        val pt = config.niPrimaryThreshold / periods
        val uel = config.niUpperEarningsLimit / periods

        var ni = 0.0
        if (niablePay > pt) {
            ni += (min(niablePay, uel) - pt) * config.niMainRate
        }
        if (niablePay > uel) {
            ni += (niablePay - uel) * config.niAdditionalRate
        }
        return ni
    }

    // --- Student loan repayments (non-cumulative: annualise this period, same as Income Tax) ---

    private fun studentLoanForPeriod(
        niablePay: Double,
        periods: Int,
        settings: PaySettings,
        config: TaxYearConfig
    ): Double {
        if (niablePay <= 0.0) return 0.0
        val annual = niablePay * periods
        var total = 0.0
        val planThreshold = when (settings.studentLoanPlan) {
            StudentLoanPlan.PLAN_1 -> config.studentLoanPlan1Threshold
            StudentLoanPlan.PLAN_2 -> config.studentLoanPlan2Threshold
            StudentLoanPlan.PLAN_4 -> config.studentLoanPlan4Threshold
            StudentLoanPlan.PLAN_5 -> config.studentLoanPlan5Threshold
            StudentLoanPlan.NONE -> null
        }
        if (planThreshold != null && annual > planThreshold) {
            total += (annual - planThreshold) * config.studentLoanRate
        }
        if (settings.hasPostgradLoan && annual > config.postgradLoanThreshold) {
            total += (annual - config.postgradLoanThreshold) * config.postgradLoanRate
        }
        return total / periods
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}
