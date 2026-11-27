package com.worktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.diag.CrashLogger
import com.worktracker.domain.PayPeriods
import com.worktracker.domain.PayslipConfig
import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaydayRule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.LocalDate

private val FREQUENCIES = listOf(PayFrequency.WEEKLY, PayFrequency.FORTNIGHTLY, PayFrequency.FOUR_WEEKLY, PayFrequency.MONTHLY)

private fun frequencyHint(f: PayFrequency) = when (f) {
    PayFrequency.WEEKLY -> "Paid every week on the same weekday."
    PayFrequency.FORTNIGHTLY -> "Paid every two weeks on the same weekday."
    PayFrequency.FOUR_WEEKLY -> "Paid every four weeks on the same weekday."
    PayFrequency.MONTHLY -> "Paid once a month — a fixed date, or the last working day."
}

/**
 * Pay cadence, payday and payroll cut-off for setup and Settings. Weekly / bi-weekly / 4-weekly /
 * monthly, with quick cut-off options (1 week, 2 weeks, none, custom days before payday) or a fixed date.
 */
@Composable
fun PayslipFields(cfg: PayslipConfig, onChange: (PayslipConfig) -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current
    var customCutOff by remember { mutableStateOf(cfg.cutOffRule == CutOffRule.DAYS_BEFORE_PAYDAY && cfg.daysBefore !in listOf(0, 7, 14)) }

    fun pickAnchor() {
        try {
            val base = if (cfg.cycleAnchorEpochDay > 0L) LocalDate.ofEpochDay(cfg.cycleAnchorEpochDay)
            else PayPeriods.nextCyclePayday(LocalDate.now(), cfg)
            android.app.DatePickerDialog(
                context,
                { _, y, m, d ->
                    val date = LocalDate.of(y, m + 1, d)
                    onChange(cfg.copy(cycleAnchorEpochDay = date.toEpochDay(), paydayValue = date.dayOfWeek.value))
                },
                base.year, base.monthValue - 1, base.dayOfMonth
            ).show()
        } catch (t: Throwable) {
            CrashLogger.get()?.record(t, fatal = false, screen = "payslip/anchor-picker")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SegmentedControl(
            listOf("Weekly", "2-weekly", "4-weekly", "Monthly"),
            FREQUENCIES.indexOf(cfg.frequency).coerceAtLeast(0),
            Modifier.fillMaxWidth()
        ) { i ->
            val f = FREQUENCIES[i]
            // Switching cadence resets payday values to that cadence's defaults but keeps the cut-off style.
            if (f != cfg.frequency) onChange(PayslipConfig(f, cutOffRule = cfg.cutOffRule, cutOffDaysBefore = cfg.cutOffDaysBefore, weekendAdjust = cfg.weekendAdjust))
        }
        Text(frequencyHint(cfg.frequency), style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)

        // ---- Payday ----
        Text("Payday", style = MaterialTheme.typography.labelLarge, color = ios.secondaryLabel)
        if (cfg.monthly) {
            SegmentedControl(
                listOf("Fixed date", "Last working day"),
                if (cfg.paydayRule == PaydayRule.FIXED_DAY) 0 else 1, Modifier.fillMaxWidth()
            ) { onChange(cfg.copy(paydayRule = if (it == 0) PaydayRule.FIXED_DAY else PaydayRule.LAST_WORKING_DAY)) }
            if (cfg.paydayRule == PaydayRule.FIXED_DAY) {
                InsetGroup(rows = listOf(
                    {
                        FieldRow("Day of month (29–31 use the month's last day)", cfg.payday.toString(), {
                            onChange(cfg.copy(paydayValue = it.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(1, 31) ?: 0))
                        }, KeyboardType.Number)
                    },
                    { SwitchRow("If it falls on a weekend, pay the Friday before", cfg.weekendAdjust) { onChange(cfg.copy(weekendAdjust = it)) } }
                ))
            }
        } else if (cfg.frequency == PayFrequency.WEEKLY) {
            WeekdayChips(cfg.payday.coerceIn(1, 7)) { onChange(cfg.copy(paydayValue = it)) }
        } else {
            InsetGroup(
                footer = "Pick any payday in your cycle — pay then repeats every ${cfg.frequency.cycleDays / 7} weeks from it.",
                rows = listOf {
                    NavRow(
                        "Next payday",
                        value = Format.day(PayPeriods.cycleAnchor(cfg).let { a ->
                            if (cfg.cycleAnchorEpochDay > 0L) a.toEpochDay() else PayPeriods.nextCyclePayday(LocalDate.now(), cfg).toEpochDay()
                        }),
                        onClick = ::pickAnchor
                    )
                }
            )
        }

        // ---- Cut-off ----
        Text("Payroll cut-off", style = MaterialTheme.typography.labelLarge, color = ios.secondaryLabel)
        val daysRule = cfg.cutOffRule == CutOffRule.DAYS_BEFORE_PAYDAY
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceCard("1 week before payday", "Hours up to 7 days before payday are paid",
                daysRule && !customCutOff && cfg.daysBefore == 7, {
                    customCutOff = false; onChange(cfg.copy(cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 7))
                })
            ChoiceCard("2 weeks before payday", "Hours up to 14 days before payday are paid",
                daysRule && !customCutOff && cfg.daysBefore == 14, {
                    customCutOff = false; onChange(cfg.copy(cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 14))
                })
            ChoiceCard("No offset", "Cut-off is payday itself — hours up to payday are paid",
                daysRule && !customCutOff && cfg.daysBefore == 0, {
                    customCutOff = false; onChange(cfg.copy(cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY, cutOffDaysBefore = 0))
                })
            ChoiceCard("Custom days before payday", "Choose any number of days (0–60)",
                daysRule && customCutOff, {
                    customCutOff = true; onChange(cfg.copy(cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY))
                })
            ChoiceCard("Fixed cut-off date", if (cfg.monthly) "Same day of the month every month" else "Same weekday every period",
                !daysRule, { customCutOff = false; onChange(cfg.copy(cutOffRule = CutOffRule.FIXED_DATE)) })
        }
        if (daysRule && customCutOff) {
            InsetGroup(rows = listOf {
                FieldRow("Days before payday", cfg.daysBefore.toString(), {
                    onChange(cfg.copy(cutOffDaysBefore = it.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(0, 60) ?: 0))
                }, KeyboardType.Number)
            })
        }
        if (!daysRule) {
            if (cfg.monthly) {
                InsetGroup(rows = listOf {
                    FieldRow("Cut-off day of month (31 = month end)", cfg.cutOff.toString(), {
                        onChange(cfg.copy(cutOffValue = it.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(1, 31) ?: 0))
                    }, KeyboardType.Number)
                })
            } else {
                WeekdayChips(cfg.cutOff.coerceIn(1, 7)) { onChange(cfg.copy(cutOffValue = it)) }
            }
        }
        PayslipPreviewLine(cfg)
    }
}

/** Current period, its cut-off date and the payday, clamped safely for any month length. */
@Composable
fun PayslipPreviewLine(cfg: PayslipConfig) {
    val ios = LocalIos.current
    val p = PayPeriods.periodContaining(Dates.today(), cfg)
    Text(
        "Current payslip period: ${Format.shortDay(p.start)} – ${Format.shortDay(p.endInclusive)} (${p.days} days). " +
            "Cut-off ${Format.day(p.endInclusive)}, paid ${Format.day(p.payDate)}.",
        style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel
    )
}
