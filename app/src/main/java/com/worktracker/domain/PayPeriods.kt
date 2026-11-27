package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import java.time.DayOfWeek
import java.time.LocalDate


/** Totals for one payslip period, base pay kept separate from allowances. */
data class PayslipSummary(
    val period: PayslipPeriod,
    val expectedHours: Double,
    val workedHours: Double,
    val baseGross: Double,
    val sundayPay: Double,
    val nightPay: Double,
    val customPay: Double,
    val adHocPay: Double
) {
    val allowances: Double get() = sundayPay + nightPay + customPay + adHocPay
    val estimatedGross: Double get() = baseGross + allowances
}

object AllowanceEngine {
    data class Totals(val sunday: Double = 0.0, val night: Double = 0.0, val custom: Double = 0.0, val adHoc: Double = 0.0) {
        val total: Double get() = sunday + night + custom + adHoc
        operator fun plus(o: Totals) = Totals(sunday + o.sunday, night + o.night, custom + o.custom, adHoc + o.adHoc)
    }

    /** Allowances earned on confirmed worked days only; unset/zero rates contribute nothing. */
    fun forCells(cells: List<DayCell>, settings: PaySettings): Totals {
        val cfg: AllowanceConfig = settings.allowances
        var t = Totals()
        for (c in cells) {
            if (c.status != DayStatus.WORKED_CONFIRMED) continue
            val rec = c.record ?: continue
            t += forRecord(c.epochDay, c.paidHours, rec, settings, cfg)
        }
        return t
    }

    fun forRecord(epochDay: Long, paidHours: Double, rec: DayRecord, settings: PaySettings, cfg: AllowanceConfig = settings.allowances): Totals {
        val rate = rec.rateOverride ?: settings.hourlyRate
        val sunday = if (Dates.mondayIndex(epochDay) == 6) cfg.sunday.amount(paidHours, rate) else 0.0
        val night = if (rec.nightShift) cfg.night.amount(paidHours, rate) else 0.0
        val applied = AllowanceConfig.decodeNames(rec.customAllowances)
        val custom = cfg.custom.filter { it.name in applied }.sumOf { it.amount(paidHours, rate) }
        val adHoc = rec.extraPay.takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
        return Totals(sunday, night, custom, adHoc)
    }

    fun summarisePayslip(
        period: PayslipPeriod,
        allRecords: List<DayRecord>,
        rota: Rota,
        settings: PaySettings,
        config: TaxYearConfig,
        configSet: TaxConfigSet? = null
    ): PayslipSummary {
        val byDay = allRecords.associateBy { it.epochDay }
        val cells = SummaryEngine.buildCells(period.range.days(), byDay, rota, settings.workStartEpochDay)
        val total = SummaryEngine.monthSummary(period.range, allRecords, rota, settings, config, configSet)
        val a = forCells(cells, settings)
        return PayslipSummary(
            period, total.expectedHours, total.workedHours,
            baseGross = (total.gross - a.total).coerceAtLeast(0.0),
            sundayPay = a.sunday, nightPay = a.night, customPay = a.custom, adHocPay = a.adHoc
        )
    }
}
