package com.worktracker.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.paySettings.collectAsStateWithLifecycle()
    val config by vm.taxConfig.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()

    IosScreen(title = "Settings") {
        ScheduleSection(schedule, vm::updateSchedule)
        PaySection(settings, vm::updatePaySettings)
        LeaveSettingsSection(settings, vm::updatePaySettings)
        RemindersSection(vm)
        RateTablesSection(config, vm::updateTaxConfig, vm::resetTaxConfig)
        BackupSection(vm)
        SectionFooter(
            "Fully offline. No ads, no tracking, no account. Your data stays on this device. " +
                "Tax, NI and absence figures are estimates based on the editable ${config.taxYearLabel} rates."
        )
    }
}

@Composable
private fun ScheduleSection(schedule: WeeklySchedule, onSave: (WeeklySchedule) -> Unit) {
    val fields = remember(schedule) { schedule.hours.map { mutableStateOf(Format.plain(it)) }.toMutableList() }
    InsetGroup(
        header = "Weekly schedule",
        footer = "Expected hours per day, repeating every week. 0 = non-working day.",
        rows = WeeklySchedule.DAY_LABELS.mapIndexed { i, label ->
            { InlineFieldRow(dayName(label), fields[i].value) { fields[i].value = it.filter { c -> c.isDigit() || c == '.' } } }
        }
    )
    Spacer(Modifier.height(12.dp))
    ContentPadding {
        PrimaryButton("Save schedule", onClick = { onSave(WeeklySchedule(fields.map { it.value.toDoubleOrNull() ?: 0.0 })) })
    }
}

@Composable
private fun PaySection(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    var rate by remember(settings) { mutableStateOf(Format.plain(settings.hourlyRate)) }
    var code by remember(settings) { mutableStateOf(settings.taxCode) }
    var ot by remember(settings) { mutableStateOf(Format.plain(settings.overtimeMultiplier)) }
    var pct by remember(settings) { mutableStateOf(Format.plain(settings.pensionPercent)) }
    var scheme by remember(settings) { mutableStateOf(settings.pensionScheme) }

    InsetGroup(
        header = "Pay",
        rows = listOf(
            { InlineFieldRow("Hourly rate (£)", rate, KeyboardType.Decimal) { rate = it.filter { c -> c.isDigit() || c == '.' } } },
            { InlineFieldRow("Tax code", code, KeyboardType.Text) { code = it.uppercase() } },
            { InlineFieldRow("Overtime ×", ot, KeyboardType.Decimal) { ot = it.filter { c -> c.isDigit() || c == '.' } } }
        )
    )
    InsetGroup(
        header = "Pension scheme",
        rows = PensionScheme.entries.map { s ->
            { SelectionRow(schemeLabel(s), s == scheme) { scheme = s } }
        }
    )
    if (scheme != PensionScheme.NONE) {
        InsetGroup(rows = listOf {
            InlineFieldRow("Contribution (%)", pct, KeyboardType.Decimal) { pct = it.filter { c -> c.isDigit() || c == '.' } }
        })
    }
    Spacer(Modifier.height(12.dp))
    ContentPadding {
        PrimaryButton("Save pay settings", onClick = {
            onSave(settings.copy(
                hourlyRate = rate.toDoubleOrNull() ?: settings.hourlyRate,
                taxCode = code.ifBlank { "1257L" },
                overtimeMultiplier = ot.toDoubleOrNull() ?: 1.0,
                pensionScheme = scheme,
                pensionPercent = pct.toDoubleOrNull() ?: 0.0
            ))
        })
    }
}

@Composable
private fun LeaveSettingsSection(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    var days by remember(settings) { mutableStateOf(Format.plain(settings.leaveEntitlementDays)) }
    var month by remember(settings) { mutableStateOf(settings.leaveYearStartMonth.toString()) }
    var day by remember(settings) { mutableStateOf(settings.leaveYearStartDay.toString()) }
    InsetGroup(
        header = "Annual leave",
        footer = "Statutory minimum is 5.6 weeks (28 days for a 5-day week).",
        rows = listOf(
            { InlineFieldRow("Entitlement (days)", days, KeyboardType.Decimal) { days = it.filter { c -> c.isDigit() || c == '.' } } },
            { InlineFieldRow("Leave year start month", month, KeyboardType.Number) { month = it.filter { c -> c.isDigit() } } },
            { InlineFieldRow("Leave year start day", day, KeyboardType.Number) { day = it.filter { c -> c.isDigit() } } }
        )
    )
    Spacer(Modifier.height(12.dp))
    ContentPadding {
        PrimaryButton("Save leave settings", onClick = {
            onSave(settings.copy(
                leaveEntitlementDays = days.toDoubleOrNull() ?: settings.leaveEntitlementDays,
                leaveYearStartMonth = (month.toIntOrNull() ?: 1).coerceIn(1, 12),
                leaveYearStartDay = (day.toIntOrNull() ?: 1).coerceIn(1, 31)
            ))
        })
    }
}

@Composable
private fun RemindersSection(vm: AppViewModel) {
    val rem by vm.reminders.collectAsStateWithLifecycle()
    InsetGroup(
        header = "Reminders",
        footer = "On-device reminders only — no internet, no tracking.",
        rows = listOf(
            { SwitchRow("Daily: confirm today's hours", rem.dailyConfirm) { vm.updateReminders(rem.copy(dailyConfirm = it)) } },
            { SwitchRow("Weekly: confirm the week", rem.weeklyConfirm) { vm.updateReminders(rem.copy(weeklyConfirm = it)) } },
            { SwitchRow("Monthly: leave balance", rem.leaveReminder) { vm.updateReminders(rem.copy(leaveReminder = it)) } }
        )
    )
    if (rem.weeklyConfirm) {
        Spacer(Modifier.height(10.dp))
        ContentPadding {
            SegmentedControl(WeeklySchedule.DAY_LABELS, rem.weeklyDayIndex) { vm.updateReminders(rem.copy(weeklyDayIndex = it)) }
        }
    }
    if (rem.anyEnabled) {
        InsetGroup(rows = listOf {
            InlineFieldRow("Reminder hour (0–23)", rem.reminderHour.toString(), KeyboardType.Number) {
                val h = it.filter { c -> c.isDigit() }.toIntOrNull()
                if (h != null && h in 0..23) vm.updateReminders(rem.copy(reminderHour = h))
            }
        })
    }
    Spacer(Modifier.height(10.dp))
    ContentPadding { PlainButton("Send a test notification", onClick = { vm.sendTestNotification() }) }
}

@Composable
private fun RateTablesSection(config: TaxYearConfig, onSave: (TaxYearConfig) -> Unit, onReset: () -> Unit) {
    val ios = LocalIos.current
    var expanded by remember { mutableStateOf(false) }
    InsetGroup(
        header = "Tax year rates (${config.taxYearLabel})",
        footer = "Editable so the app never goes stale. Update when HMRC changes figures each April.",
        rows = listOf {
            NavRow(if (expanded) "Hide rates" else "Edit rates", titleColor = ios.blue, showChevron = false) { expanded = !expanded }
        }
    )
    if (expanded) {
        var pa by remember(config) { mutableStateOf(Format.plain(config.personalAllowance)) }
        var brl by remember(config) { mutableStateOf(Format.plain(config.basicRateLimit)) }
        var art by remember(config) { mutableStateOf(Format.plain(config.additionalRateThreshold)) }
        var br by remember(config) { mutableStateOf(Format.plain(config.basicRate * 100)) }
        var hr by remember(config) { mutableStateOf(Format.plain(config.higherRate * 100)) }
        var ar by remember(config) { mutableStateOf(Format.plain(config.additionalRate * 100)) }
        var nipt by remember(config) { mutableStateOf(Format.plain(config.niPrimaryThreshold)) }
        var niuel by remember(config) { mutableStateOf(Format.plain(config.niUpperEarningsLimit)) }
        var nimain by remember(config) { mutableStateOf(Format.plain(config.niMainRate * 100)) }
        var niadd by remember(config) { mutableStateOf(Format.plain(config.niAdditionalRate * 100)) }
        var ssp by remember(config) { mutableStateOf(Format.plain(config.sspWeeklyRate)) }
        var sspPct by remember(config) { mutableStateOf(Format.plain(config.sspPercentOfAwe * 100)) }

        InsetGroup(
            header = "Income tax",
            rows = listOf(
                { InlineFieldRow("Personal allowance (£/yr)", pa, KeyboardType.Decimal) { pa = num(it) } },
                { InlineFieldRow("Basic rate limit (£/yr)", brl, KeyboardType.Decimal) { brl = num(it) } },
                { InlineFieldRow("Additional threshold (£/yr)", art, KeyboardType.Decimal) { art = num(it) } },
                { InlineFieldRow("Basic rate (%)", br, KeyboardType.Decimal) { br = num(it) } },
                { InlineFieldRow("Higher rate (%)", hr, KeyboardType.Decimal) { hr = num(it) } },
                { InlineFieldRow("Additional rate (%)", ar, KeyboardType.Decimal) { ar = num(it) } }
            )
        )
        InsetGroup(
            header = "National Insurance & SSP",
            rows = listOf(
                { InlineFieldRow("NI primary threshold (£/yr)", nipt, KeyboardType.Decimal) { nipt = num(it) } },
                { InlineFieldRow("NI upper earnings (£/yr)", niuel, KeyboardType.Decimal) { niuel = num(it) } },
                { InlineFieldRow("NI main rate (%)", nimain, KeyboardType.Decimal) { nimain = num(it) } },
                { InlineFieldRow("NI additional rate (%)", niadd, KeyboardType.Decimal) { niadd = num(it) } },
                { InlineFieldRow("SSP weekly rate (£)", ssp, KeyboardType.Decimal) { ssp = num(it) } },
                { InlineFieldRow("SSP cap (% of AWE)", sspPct, KeyboardType.Decimal) { sspPct = num(it) } }
            )
        )
        Spacer(Modifier.height(12.dp))
        ContentPadding {
            PrimaryButton("Save rates", onClick = {
                onSave(config.copy(
                    personalAllowance = pa.toDoubleOrNull() ?: config.personalAllowance,
                    basicRateLimit = brl.toDoubleOrNull() ?: config.basicRateLimit,
                    additionalRateThreshold = art.toDoubleOrNull() ?: config.additionalRateThreshold,
                    basicRate = (br.toDoubleOrNull() ?: config.basicRate * 100) / 100,
                    higherRate = (hr.toDoubleOrNull() ?: config.higherRate * 100) / 100,
                    additionalRate = (ar.toDoubleOrNull() ?: config.additionalRate * 100) / 100,
                    niPrimaryThreshold = nipt.toDoubleOrNull() ?: config.niPrimaryThreshold,
                    niUpperEarningsLimit = niuel.toDoubleOrNull() ?: config.niUpperEarningsLimit,
                    niMainRate = (nimain.toDoubleOrNull() ?: config.niMainRate * 100) / 100,
                    niAdditionalRate = (niadd.toDoubleOrNull() ?: config.niAdditionalRate * 100) / 100,
                    sspWeeklyRate = ssp.toDoubleOrNull() ?: config.sspWeeklyRate,
                    sspPercentOfAwe = (sspPct.toDoubleOrNull() ?: config.sspPercentOfAwe * 100) / 100
                ))
            })
        }
        Spacer(Modifier.height(10.dp))
        ContentPadding { PlainButton("Reset to ${config.taxYearLabel} defaults", onClick = onReset) }
    }
}

@Composable
private fun BackupSection(vm: AppViewModel) {
    val ios = LocalIos.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmUri by remember { mutableStateOf<Uri?>(null) }
    fun toast(m: String) = android.widget.Toast.makeText(context, m, android.widget.Toast.LENGTH_SHORT).show()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = vm.buildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }.onSuccess { toast("Backup saved") }.onFailure { toast("Backup failed") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmUri = uri
    }

    InsetGroup(
        header = "Backup & restore",
        footer = "Save all your data to a JSON file you control, or restore it on a new phone. Restoring replaces everything.",
        rows = listOf(
            { NavRow("Back up (export JSON)", titleColor = ios.blue, showChevron = false) { exportLauncher.launch("worktracker_backup.json") } },
            { NavRow("Restore (import JSON)", titleColor = ios.blue, showChevron = false) { importLauncher.launch(arrayOf("application/json", "*/*")) } }
        )
    )

    if (confirmUri != null) {
        AlertDialog(
            onDismissRequest = { confirmUri = null },
            title = { Text("Restore backup?") },
            text = { Text("This replaces all data currently in the app with the backup file. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = confirmUri!!; confirmUri = null
                    scope.launch {
                        runCatching {
                            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("empty")
                            vm.restoreFromJson(json)
                        }.onSuccess { toast("Data restored") }.onFailure { toast("Restore failed: invalid file") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmUri = null }) { Text("Cancel") } }
        )
    }
}

// --- small shared pieces ---

@Composable
private fun InlineFieldRow(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit
) {
    val ios = LocalIos.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ios.label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        IosField(value, onChange, "", Modifier.width(120.dp), keyboardType)
    }
}

@Composable
private fun SelectionRow(title: String, selected: Boolean, onClick: () -> Unit) {
    val ios = LocalIos.current
    NavRow(
        title = title,
        showChevron = false,
        onClick = onClick,
        trailing = { if (selected) Icon(Icons.Filled.Check, null, tint = ios.blue) }
    )
}

private fun num(s: String) = s.filter { it.isDigit() || it == '.' }

private fun dayName(short: String) = when (short) {
    "Mon" -> "Monday"; "Tue" -> "Tuesday"; "Wed" -> "Wednesday"; "Thu" -> "Thursday"
    "Fri" -> "Friday"; "Sat" -> "Saturday"; else -> "Sunday"
}

private fun schemeLabel(s: PensionScheme): String = when (s) {
    PensionScheme.NET_PAY_ARRANGEMENT -> "Net pay arrangement (before tax)"
    PensionScheme.RELIEF_AT_SOURCE -> "Relief at source (after tax)"
    PensionScheme.SALARY_SACRIFICE -> "Salary sacrifice (before tax & NI)"
    PensionScheme.NONE -> "No pension"
}
