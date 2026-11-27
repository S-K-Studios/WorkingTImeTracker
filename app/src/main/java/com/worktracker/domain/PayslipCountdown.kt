package com.worktracker.domain

import com.worktracker.util.Format

/**
 * Where "today" sits in the active job's payslip cycle: days until the payroll cut-off, the cut-off
 * date and the next payday. Today is always inside the current period, so [daysUntilCutOff] is >= 0.
 */
data class PayslipCountdown(val period: PayslipPeriod, val daysUntilCutOff: Int) {
    val cutOffDate: Long get() = period.endInclusive
    val payDate: Long get() = period.payDate

    val headline: String
        get() = when (daysUntilCutOff) {
            0 -> "Cut-off today"
            1 -> "Cut-off tomorrow"
            else -> "Cut-off in $daysUntilCutOff days"
        }

    val detail: String get() = "${Format.shortDay(cutOffDate)} cut-off · paid ${Format.shortDay(payDate)}"

    /** Calm one-liner answering "does today's work land on this payslip?". */
    val reassurance: String
        get() = if (daysUntilCutOff <= 1) "Last chance to confirm hours for this payslip."
        else "Today's hours count towards this payslip."

    /** True when the cut-off is close enough to nudge (today or tomorrow). */
    val urgent: Boolean get() = daysUntilCutOff <= 1

    companion object {
        fun of(today: Long, cfg: PayslipConfig): PayslipCountdown {
            val p = PayPeriods.periodContaining(today, cfg)
            return PayslipCountdown(p, (p.endInclusive - today).toInt().coerceAtLeast(0))
        }
    }
}
