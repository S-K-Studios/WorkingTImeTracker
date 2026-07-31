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
    val nationalInsurance: Double
) {
    val takeHome: Double get() = gross - incomeTax - nationalInsurance - pension
    val totalDeductions: Double get() = incomeTax + nationalInsurance + pension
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
        if (gross <= 0.0) return PayBreakdown(0.0, 0.0, 0.0, 0.0)

        val periods = settings.payFrequency.periodsPerYear
        val pension = when (settings.pensionScheme) {
            PensionScheme.NONE -> 0.0
            else -> gross * (settings.pensionPercent / 100.0)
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

        return PayBreakdown(
            gross = round2(gross),
            pension = round2(pension),
            incomeTax = round2(incomeTax),
            nationalInsurance = round2(ni)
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
        val code = taxCode.trim().uppercase()

        // Whole-income flat-rate codes.
        when {
            code == "NT" -> return 0.0
            code == "BR" -> return income * config.basicRate
            code == "D0" -> return income * config.higherRate
            code == "D1" -> return income * config.additionalRate
        }

        val allowance = allowanceForCode(code, income, config)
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

    private fun allowanceForCode(code: String, income: Double, config: TaxYearConfig): Double {
        val digits = code.dropLast(1).filter { it.isDigit() }
        val base: Double = when {
            code == "0T" -> 0.0
            code.startsWith("K") -> {
                val n = code.drop(1).filter { it.isDigit() }.toIntOrNull() ?: 0
                return -(n * 10.0) // negative allowance; no taper on K codes here
            }
            code.endsWith("L") || code.endsWith("M") || code.endsWith("N") ->
                (digits.toIntOrNull()?.times(10.0)) ?: config.personalAllowance
            else -> config.personalAllowance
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

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}
