package com.worktracker.domain

import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PaydayRule
import com.worktracker.util.DayRange
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pay cadence, payday and payroll cut-off.
 *
 * Paydays: WEEKLY = every [payday] weekday; FORTNIGHTLY / FOUR_WEEKLY = every 14 / 28 days from
 * [cycleAnchorEpochDay] (a known payday); MONTHLY = a fixed day of month (clamped to month length,
 * optionally moved back to Friday when it lands on a weekend) or the last working day.
 *
 * Cut-off: either a fixed weekday / day of month ([CutOffRule.FIXED_DATE]) or N days before payday
 * ([CutOffRule.DAYS_BEFORE_PAYDAY]; 0 = cut-off on payday itself). Work up to and including the
 * cut-off date is paid on that payday. A value of 0 in the *Value fields means "use the default".
 */
data class PayslipConfig(
    val frequency: PayFrequency = PayFrequency.WEEKLY,
    val paydayValue: Int = 0,
    val cutOffValue: Int = 0,
    val paydayRule: PaydayRule = PaydayRule.FIXED_DAY,
    val cutOffRule: CutOffRule = CutOffRule.FIXED_DATE,
    val cutOffDaysBefore: Int = 0,
    val cycleAnchorEpochDay: Long = 0L,
    val weekendAdjust: Boolean = true,
    val bankHolidayRegion: com.worktracker.pay.UkNation = com.worktracker.pay.UkNation.ENGLAND_WALES,
    val skipBankHolidays: Boolean = true
) {
    val monthly: Boolean get() = frequency == PayFrequency.MONTHLY

    /** Weekday 1–7 (cyclic cadences) or day of month (monthly). */
    val payday: Int get() = if (paydayValue > 0) paydayValue else if (monthly) 28 else 5
    val cutOff: Int get() = if (cutOffValue > 0) cutOffValue else if (monthly) 31 else 7
    val daysBefore: Int get() = cutOffDaysBefore.coerceIn(0, 60)

    /** One-line description used in Settings outlines and the setup summary. */
    fun summary(): String {
        val pay = when {
            monthly && paydayRule == PaydayRule.LAST_WORKING_DAY -> "last working day"
            monthly -> "${ordinal(payday.coerceIn(1, 31))}"
            else -> weekdayName(effectivePaydayWeekday()) + "s"
        }
        val cut = when {
            cutOffRule == CutOffRule.DAYS_BEFORE_PAYDAY -> offsetLabel(daysBefore)
            monthly -> "cut-off ${ordinal(cutOff.coerceIn(1, 31))}"
            else -> "cut-off ${weekdayName(cutOff.coerceIn(1, 7))}s"
        }
        return "${frequency.label} · paid $pay · $cut"
    }

    internal fun effectivePaydayWeekday(): Int =
        if (!monthly && frequency != PayFrequency.WEEKLY && cycleAnchorEpochDay > 0L)
            LocalDate.ofEpochDay(cycleAnchorEpochDay).dayOfWeek.value
        else payday.coerceIn(1, 7)

    companion object {
        fun offsetLabel(days: Int) = when (days) {
            0 -> "cut-off on payday"
            7 -> "cut-off 1 week before payday"
            14 -> "cut-off 2 weeks before payday"
            else -> "cut-off $days days before payday"
        }
        fun weekdayName(d: Int): String = DayOfWeek.of(d.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, Locale.UK)
        fun ordinal(n: Int): String {
            val s = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
            return "$n$s"
        }
    }
}

fun PaySettings.payslipConfig() = PayslipConfig(
    payslipFrequency, paydayValue, cutOffValue, paydayRule, cutOffRule, cutOffDaysBefore, cycleAnchorEpochDay, weekendAdjust,
    bankHolidayRegion, paydaySkipBankHolidays
)

/** One payslip period: [start]..[endInclusive] of worked days, paid on [payDate]. */
data class PayslipPeriod(val start: Long, val endInclusive: Long, val payDate: Long) {
    val days: Int get() = (endInclusive - start + 1).toInt()
    val range: DayRange get() = DayRange(start, endInclusive + 1)
}

object PayPeriods {
    /** Reference Monday used when a fortnightly / 4-weekly cycle has no anchor yet. */
    private val DEFAULT_ANCHOR_BASE: LocalDate = LocalDate.of(2024, 1, 1)

    private fun clamp(ym: YearMonth, day: Int): LocalDate = ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    private fun isWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

    /** A payday in the cycle: the anchor if set, otherwise the first chosen weekday after the base date. */
    fun cycleAnchor(cfg: PayslipConfig): LocalDate {
        if (cfg.frequency != PayFrequency.WEEKLY && cfg.cycleAnchorEpochDay > 0L) return LocalDate.ofEpochDay(cfg.cycleAnchorEpochDay)
        var d = DEFAULT_ANCHOR_BASE
        while (d.dayOfWeek.value != cfg.effectivePaydayWeekday()) d = d.plusDays(1)
        return d
    }

    /** The first date on or after [from] that falls on the cycle (useful for suggesting a "next payday"). */
    fun nextCyclePayday(from: LocalDate, cfg: PayslipConfig): LocalDate {
        val l = cfg.frequency.cycleDays.coerceAtLeast(7).toLong()
        val a = cycleAnchor(cfg)
        val k = Math.floorDiv(from.toEpochDay() - a.toEpochDay() + l - 1, l)
        return a.plusDays(k * l)
    }

    private fun monthlyPayday(ym: YearMonth, cfg: PayslipConfig): LocalDate {
        if (cfg.paydayRule == PaydayRule.LAST_WORKING_DAY) {
            return BankHolidays.onOrBeforeWorkingDay(ym.atEndOfMonth(), cfg.bankHolidayRegion, cfg.skipBankHolidays)
        }
        var d = clamp(ym, cfg.payday)
        val onWeekend = isWeekend(d)
        val onBankHoliday = cfg.skipBankHolidays && BankHolidays.isBankHoliday(d, cfg.bankHolidayRegion)
        if ((cfg.weekendAdjust && onWeekend) || onBankHoliday) {
            d = BankHolidays.onOrBeforeWorkingDay(d, cfg.bankHolidayRegion, cfg.skipBankHolidays)
        }
        return d
    }

    /** The cut-off date (last day included) for the pay run paid on [payday]. */
    private fun cutOffFor(payday: LocalDate, cfg: PayslipConfig): LocalDate {
        if (cfg.cutOffRule == CutOffRule.DAYS_BEFORE_PAYDAY) return payday.minusDays(cfg.daysBefore.toLong())
        return if (cfg.monthly) {
            val ym = YearMonth.from(payday)
            val same = clamp(ym, cfg.cutOff)
            if (same.isBefore(payday)) same else clamp(ym.minusMonths(1), cfg.cutOff)
        } else {
            var delta = Math.floorMod(payday.dayOfWeek.value - cfg.cutOff.coerceIn(1, 7), 7)
            if (delta == 0) delta = 7 // the latest cut-off weekday strictly before payday
            payday.minusDays(delta.toLong())
        }
    }

    /** The payslip period that contains [epochDay]. Handles month-end clamping and every cadence. */
    fun periodContaining(epochDay: Long, cfg: PayslipConfig): PayslipPeriod {
        val d = LocalDate.ofEpochDay(epochDay)
        return if (cfg.monthly) monthlyPeriod(d, cfg) else cyclicPeriod(d, cfg)
    }

    private fun cyclicPeriod(d: LocalDate, cfg: PayslipConfig): PayslipPeriod {
        val l = cfg.frequency.cycleDays.toLong()
        var payday = nextCyclePayday(d, cfg)
        repeat(30) {
            val end = cutOffFor(payday, cfg)
            if (!end.isBefore(d)) return PayslipPeriod(end.minusDays(l - 1).toEpochDay(), end.toEpochDay(), payday.toEpochDay())
            payday = payday.plusDays(l)
        }
        error("no pay period found") // unreachable: offsets are capped at 60 days
    }

    /**
     * Cut-off for the pay run of month [ym]. A fixed cut-off date is measured from the nominal
     * payday (before any weekend / bank-holiday shift), so moving a payday earlier never drags the
     * pay periods with it; an "N days before payday" cut-off follows the actual payday.
     */
    private fun monthlyCutOff(ym: YearMonth, cfg: PayslipConfig): LocalDate {
        val nominal = if (cfg.paydayRule == PaydayRule.LAST_WORKING_DAY) ym.atEndOfMonth() else clamp(ym, cfg.payday)
        return cutOffFor(if (cfg.cutOffRule == CutOffRule.DAYS_BEFORE_PAYDAY) monthlyPayday(ym, cfg) else nominal, cfg)
    }

    private fun monthlyPeriod(d: LocalDate, cfg: PayslipConfig): PayslipPeriod {
        var ym = YearMonth.from(d).minusMonths(3)
        repeat(12) {
            val payday = monthlyPayday(ym, cfg)
            val end = monthlyCutOff(ym, cfg)
            if (!end.isBefore(d)) {
                val prevEnd = monthlyCutOff(ym.minusMonths(1), cfg)
                return PayslipPeriod(prevEnd.plusDays(1).toEpochDay(), end.toEpochDay(), payday.toEpochDay())
            }
            ym = ym.plusMonths(1)
        }
        error("no pay period found")
    }

    fun previous(p: PayslipPeriod, cfg: PayslipConfig) = periodContaining(p.start - 1, cfg)
    fun next(p: PayslipPeriod, cfg: PayslipConfig) = periodContaining(p.endInclusive + 1, cfg)
}
