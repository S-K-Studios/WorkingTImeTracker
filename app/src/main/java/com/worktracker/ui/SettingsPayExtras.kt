package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.domain.AllowanceEngine
import com.worktracker.domain.PayPeriods
import com.worktracker.domain.payslipConfig
import com.worktracker.util.Dates
import com.worktracker.util.Format

/** Settings: payday, payroll cut-off and the active payslip period with base vs allowance totals. */
@Composable
fun PayslipSettingsSection(vm: AppViewModel) {
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val records by vm.recordsForCurrentJob.collectAsStateWithLifecycle()
    val rota by vm.currentRota.collectAsStateWithLifecycle()
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableStateOf(0) }

    CollapsibleHeader("Pay cycle & cut-off", expanded, subtitle = SettingsOutlines.payslip(settings)) { expanded = !expanded }
    AnimatedSection(expanded) {

    val cfg = settings.payslipConfig()
    Spacer(Modifier.height(4.dp))
    ContentPadding {
        PayslipFields(cfg) { n ->
            offset = 0
            vm.updateCurrentJobSettings(settings.copy(
                payslipFrequency = n.frequency, paydayValue = n.paydayValue, cutOffValue = n.cutOffValue,
                paydayRule = n.paydayRule, cutOffRule = n.cutOffRule, cutOffDaysBefore = n.cutOffDaysBefore,
                cycleAnchorEpochDay = n.cycleAnchorEpochDay, weekendAdjust = n.weekendAdjust
            ))
        }
    }
    Spacer(Modifier.height(8.dp))

    var period = PayPeriods.periodContaining(Dates.today(), cfg)
    repeat(kotlin.math.abs(offset)) { period = if (offset < 0) PayPeriods.previous(period, cfg) else PayPeriods.next(period, cfg) }
    val summary = remember(period, records, rota, settings, configSet) {
        try {
            AllowanceEngine.summarisePayslip(period, records, rota, settings, configSet.forEpochDay(period.start), configSet)
        } catch (t: Throwable) {
            com.worktracker.diag.CrashLogger.get()?.record(t, fatal = false, screen = "settings/payslip")
            null
        }
    }
    val estimate = summary?.let { com.worktracker.domain.TakeHome.estimate(it.estimatedGross, settings, configSet.forEpochDay(period.start)) }
    InsetGroup(
        header = "Payslip · ${Format.shortDay(period.start)} – ${Format.shortDay(period.endInclusive)}",
        footer = "Confirmed shifts only. Estimated gross includes allowances. Paid ${Format.day(period.payDate)}." +
            (if (estimate != null) " " + com.worktracker.domain.TakeHome.DISCLAIMER else ""),
        rows = buildList<@Composable () -> Unit> {
            add { NavRow("Earlier period", showChevron = false, onClick = { offset-- }) }
            add { ValueRow("Days in period", "${period.days}") }
            if (summary != null && summary.workedHours == 0.0 && summary.allowances == 0.0) {
                add { StackedRow("No confirmed shifts in this period yet", "Confirm days from Home or History and they will total up here.") }
            }
            if (summary != null) {
                add { ValueRow("Hours (worked / expected)", "${Format.hours(summary.workedHours)} / ${Format.hours(summary.expectedHours)}") }
                add { ValueRow("Base pay", Format.money(summary.baseGross)) }
                if (summary.sundayPay > 0) add { ValueRow("Sunday premium", Format.money(summary.sundayPay)) }
                if (summary.nightPay > 0) add { ValueRow("Night allowance", Format.money(summary.nightPay)) }
                if (summary.customPay > 0) add { ValueRow("Custom allowances", Format.money(summary.customPay)) }
                if (summary.adHocPay > 0) add { ValueRow("Ad-hoc extras", Format.money(summary.adHocPay)) }
                add { ValueRow("Allowances total", Format.money(summary.allowances)) }
                add { ValueRow("Estimated gross", Format.money(summary.estimatedGross), bold = true) }
                add { SwitchRow("Show Estimated Take-Home", settings.showTakeHome, subtitle = "Optional estimate of tax, NI and pension") { vm.updateCurrentJobSettings(settings.copy(showTakeHome = it)) } }
                if (estimate != null) {
                    add { ValueRow("Income Tax (est.)", "− " + Format.money(estimate.incomeTax)) }
                    add { ValueRow("National Insurance (est.)", "− " + Format.money(estimate.nationalInsurance)) }
                    add { ValueRow("Pension", "− " + Format.money(estimate.pension)) }
                    if (estimate.studentLoan > 0.0) add { ValueRow("Student loan (est.)", "− " + Format.money(estimate.studentLoan)) }
                    add { ValueRow("Estimated take-home", Format.money(estimate.takeHome), bold = true) }
                }
            }
            add { NavRow("Later period", showChevron = false, onClick = { offset++ }) }
        }
    )
    }
}

/** Settings: Sunday premium, night allowance, custom allowances. */
@Composable
fun AllowanceSettingsSection(vm: AppViewModel) {
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Extra pay & allowances", expanded, subtitle = SettingsOutlines.allowances(settings)) { expanded = !expanded }
    AnimatedSection(expanded) {
    Spacer(Modifier.height(4.dp))
    AllowanceEditor(settings.allowances) { vm.updateCurrentJobSettings(settings.copy(allowances = it)) }
    }
}

/** Settings: pattern length (1–4) as cards; stored weeks are kept so Week 1 is never lost. */
@Composable
fun PatternLengthSetting(current: Int, onSelect: (Int) -> Unit) {
    PatternCards(current.coerceIn(1, 4), onSelect)
}
