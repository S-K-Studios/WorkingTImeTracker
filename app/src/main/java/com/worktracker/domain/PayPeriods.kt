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

/**
 * Payday and payroll cut-off. Meaning of the values depends on [frequency]:
 * - WEEKLY: ISO weekday 1 (Mon) … 7 (Sun). Default cut-off Sunday, payday Friday.
 * - MONTHLY: day of month 1…31, clamped to the month's length (31 = month end).
 *   Default cut-off 31 (month end), payday 28.
 * A value of 0 means "not set" and falls back to the default.
 */
data class PayslipConfig(
    val frequency: PayFrequency = PayFrequency.WEEKLY,
    val paydayValue: Int = 0,
    val cutOffValue: Int = 0
) {
    val payday: Int get() = if (paydayValue > 0) paydayValue else if (frequency == PayFrequency.WEEKLY) 5 else 28
    val cutOff: Int get() = if (cutOffValue > 0) cutOffValue else if (frequency == PayFrequency.WEEKLY) 7 else 31
}

fun PaySettings.payslipConfig() = PayslipConfig(payslipFrequency, paydayValue, cutOffValue)

/** One payslip period: [start]..[endInclusive] of worked days, paid on [payDate]. */
data class PayslipPeriod(val start: Long, val endInclusive: Long, val payDate: Long) {
    val days: Int get() = (endInclusive - start + 1).toInt()
    val range: DayRange get() = DayRange(start, endInclusive + 1)
}

object PayPeriods {

    private fun clamp(y: Int, m: Int, day: Int): LocalDate {
        val ym = java.time.YearMonth.of(y, m)
        return ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    }

    private fun monthOf(d: LocalDate) = java.time.YearMonth.of(d.year, d.monthValue)

    /** The payslip period that contains [epochDay]. Month-end clamping handles 28–31 day months. */
    fun periodContaining(epochDay: Long, cfg: PayslipConfig): PayslipPeriod {
        val d = LocalDate.ofEpochDay(epochDay)
        return if (cfg.frequency == PayFrequency.WEEKLY) {
            val w = cfg.cutOff.coerceIn(1, 7)
            val delta = Math.floorMod(w - d.dayOfWeek.value, 7)
            val end = d.plusDays(delta.toLong())
            period(end.minusDays(6), end, cfg)
        } else {
            val ym = monthOf(d)
            val thisEnd = clamp(ym.year, ym.monthValue, cfg.cutOff)
            val end = if (!d.isAfter(thisEnd)) thisEnd else {
                val n = ym.plusMonths(1); clamp(n.year, n.monthValue, cfg.cutOff)
            }
            val em = monthOf(end).minusMonths(1)
            val prevEnd = clamp(em.year, em.monthValue, cfg.cutOff)
            period(prevEnd.plusDays(1), end, cfg)
        }
    }

    fun previous(p: PayslipPeriod, cfg: PayslipConfig) = periodContaining(p.start - 1, cfg)
    fun next(p: PayslipPeriod, cfg: PayslipConfig) = periodContaining(p.endInclusive + 1, cfg)

    private fun period(start: LocalDate, end: LocalDate, cfg: PayslipConfig) =
        PayslipPeriod(start.toEpochDay(), end.toEpochDay(), payDateAfter(end, cfg).toEpochDay())

    /** First payday strictly after the period's cut-off date. */
    private fun payDateAfter(end: LocalDate, cfg: PayslipConfig): LocalDate =
        if (cfg.frequency == PayFrequency.WEEKLY) {
            val target = DayOfWeek.of(cfg.payday.coerceIn(1, 7))
            var d = end.plusDays(1)
            while (d.dayOfWeek != target) d = d.plusDays(1)
            d
        } else {
            val ym = monthOf(end)
            val same = clamp(ym.year, ym.monthValue, cfg.payday)
            if (same.isAfter(end)) same else { val n = ym.plusMonths(1); clamp(n.year, n.monthValue, cfg.payday) }
        }
}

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
