package com.worktracker.domain

import com.worktracker.pay.PayBreakdown
import com.worktracker.pay.PayCalculator
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxYearConfig

/**
 * Optional, offline take-home ESTIMATE for one payslip period. Gross pay + allowances stays the
 * authoritative figure; this only subtracts estimated Income Tax, employee NI, pension and any
 * student loan using the job's tax code, NI and pension settings. Never an official payroll figure.
 */
object TakeHome {
    const val DISCLAIMER = "Estimate only — not an official HMRC or payroll figure. Gross pay including allowances is the figure to rely on."

    /**
     * Estimate for [gross] earned in one pay period of the job's payslip cadence
     * (weekly / bi-weekly / 4-weekly / monthly). Null when the user has switched the estimate off.
     */
    fun estimate(gross: Double, settings: PaySettings, config: TaxYearConfig): PayBreakdown? {
        if (!settings.showTakeHome) return null
        val forCadence = settings.copy(payFrequency = settings.payslipFrequency)
        return PayCalculator.forPeriod(gross.coerceAtLeast(0.0), forCadence, config)
    }
}
