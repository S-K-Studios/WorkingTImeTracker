package com.worktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.Format

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.paySettings.collectAsStateWithLifecycle()
    val config by vm.taxConfig.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        ScheduleCard(schedule, onSave = vm::updateSchedule)
        LeaveSettingsCard(settings, onSave = vm::updatePaySettings)
        PaySettingsCard(settings, onSave = vm::updatePaySettings)
        RateTablesCard(config, onSave = vm::updateTaxConfig, onReset = vm::resetTaxConfig)
        NotificationsCard(vm)
        BackupCard(vm)

        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("About", fontWeight = FontWeight.Bold)
                Text("Fully offline. No ads, no tracking, no account. Your data stays on this device " +
                    "and can be exported to CSV at any time.", style = MaterialTheme.typography.bodySmall)
                Text("Tax & NI figures are estimates based on the editable ${config.taxYearLabel} rates above.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleCard(schedule: WeeklySchedule, onSave: (WeeklySchedule) -> Unit) {
    val fields = remember(schedule) {
        schedule.hours.map { mutableStateOf(Format.plain(it)) }.toMutableList()
    }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Weekly schedule", fontWeight = FontWeight.Bold)
            Text("Expected hours per day, repeating every week. 0 = non-working day. " +
                "Working days are pre-filled for you to confirm.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WeeklySchedule.DAY_LABELS.forEachIndexed { i, label ->
                    OutlinedTextField(
                        value = fields[i].value,
                        onValueChange = { fields[i].value = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(label) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(96.dp)
                    )
                }
            }
            Button(
                onClick = { onSave(WeeklySchedule(fields.map { it.value.toDoubleOrNull() ?: 0.0 })) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save schedule") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsCard(vm: AppViewModel) {
    val rem by vm.reminders.collectAsStateWithLifecycle()
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reminders", fontWeight = FontWeight.Bold)
            Text("On-device reminders only — no internet, no tracking.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

            ToggleRow("Daily: confirm today's hours", rem.dailyConfirm) {
                vm.updateReminders(rem.copy(dailyConfirm = it))
            }
            ToggleRow("Weekly: confirm this week's hours", rem.weeklyConfirm) {
                vm.updateReminders(rem.copy(weeklyConfirm = it))
            }
            ToggleRow("Monthly: annual leave balance", rem.leaveReminder) {
                vm.updateReminders(rem.copy(leaveReminder = it))
            }

            if (rem.weeklyConfirm) {
                Text("Weekly reminder day", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeeklySchedule.DAY_LABELS.forEachIndexed { i, label ->
                        FilterChip(selected = rem.weeklyDayIndex == i,
                            onClick = { vm.updateReminders(rem.copy(weeklyDayIndex = i)) },
                            label = { Text(label) })
                    }
                }
            }

            if (rem.anyEnabled) {
                OutlinedTextField(
                    value = rem.reminderHour.toString(),
                    onValueChange = {
                        val h = it.filter { c -> c.isDigit() }.toIntOrNull()
                        if (h != null && h in 0..23) vm.updateReminders(rem.copy(reminderHour = h))
                    },
                    label = { Text("Reminder time (hour, 0–23)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(onClick = { vm.sendTestNotification() }, modifier = Modifier.fillMaxWidth()) {
                Text("Send a test notification")
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun BackupCard(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmUri by remember { mutableStateOf<android.net.Uri?>(null) }

    fun toast(msg: String) = android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = vm.buildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }.onSuccess { toast("Backup saved") }.onFailure { toast("Backup failed") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) confirmUri = uri }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Backup & restore", fontWeight = FontWeight.Bold)
            Text("Save all your data to a JSON file you control, or restore it on a new phone. " +
                "Restoring replaces everything currently in the app.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            Button(onClick = { exportLauncher.launch("worktracker_backup.json") },
                modifier = Modifier.fillMaxWidth()) { Text("Back up (export JSON)") }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()) { Text("Restore (import JSON)") }
        }
    }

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
                            val json = context.contentResolver.openInputStream(uri)
                                ?.bufferedReader()?.use { it.readText() } ?: error("empty")
                            vm.restoreFromJson(json)
                        }.onSuccess { toast("Data restored") }
                            .onFailure { toast("Restore failed: invalid file") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmUri = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeaveSettingsCard(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    var days by remember(settings) { mutableStateOf(Format.plain(settings.leaveEntitlementDays)) }
    var month by remember(settings) { mutableStateOf(settings.leaveYearStartMonth.toString()) }
    var day by remember(settings) { mutableStateOf(settings.leaveYearStartDay.toString()) }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Annual leave", fontWeight = FontWeight.Bold)
            Text("Statutory minimum is 5.6 weeks (28 days for a 5-day week).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            OutlinedTextField(
                value = days, onValueChange = { days = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Entitlement (days per year)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = month, onValueChange = { month = it.filter { c -> c.isDigit() } },
                    label = { Text("Year start month") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(160.dp)
                )
                OutlinedTextField(
                    value = day, onValueChange = { day = it.filter { c -> c.isDigit() } },
                    label = { Text("Day") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(120.dp)
                )
            }
            Button(
                onClick = {
                    onSave(settings.copy(
                        leaveEntitlementDays = days.toDoubleOrNull() ?: settings.leaveEntitlementDays,
                        leaveYearStartMonth = (month.toIntOrNull() ?: 1).coerceIn(1, 12),
                        leaveYearStartDay = (day.toIntOrNull() ?: 1).coerceIn(1, 31)
                    ))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save leave settings") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaySettingsCard(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    var rate by remember(settings) { mutableStateOf(settings.hourlyRate.toString()) }
    var code by remember(settings) { mutableStateOf(settings.taxCode) }
    var scheme by remember(settings) { mutableStateOf(settings.pensionScheme) }
    var pct by remember(settings) { mutableStateOf(settings.pensionPercent.toString()) }
    var ot by remember(settings) { mutableStateOf(Format.plain(settings.overtimeMultiplier)) }
    var schemeOpen by remember { mutableStateOf(false) }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pay", fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = rate, onValueChange = { rate = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Hourly rate (£)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = code, onValueChange = { code = it.uppercase() },
                label = { Text("Tax code") }, modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = ot, onValueChange = { ot = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Overtime multiplier (1 = off, e.g. 1.5)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(expanded = schemeOpen, onExpandedChange = { schemeOpen = it }) {
                OutlinedTextField(
                    value = schemeLabel(scheme), onValueChange = {}, readOnly = true,
                    label = { Text("Pension scheme") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = schemeOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = schemeOpen, onDismissRequest = { schemeOpen = false }
                ) {
                    PensionScheme.entries.forEach { s ->
                        DropdownMenuItem(text = { Text(schemeLabel(s)) },
                            onClick = { scheme = s; schemeOpen = false })
                    }
                }
            }

            if (scheme != PensionScheme.NONE) {
                OutlinedTextField(
                    value = pct, onValueChange = { pct = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Pension contribution (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            hourlyRate = rate.toDoubleOrNull() ?: settings.hourlyRate,
                            taxCode = code.ifBlank { "1257L" },
                            pensionScheme = scheme,
                            pensionPercent = pct.toDoubleOrNull() ?: 0.0,
                            overtimeMultiplier = ot.toDoubleOrNull() ?: 1.0
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save pay settings") }
        }
    }
}

@Composable
private fun RateTablesCard(config: TaxYearConfig, onSave: (TaxYearConfig) -> Unit, onReset: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Tax year rates (${config.taxYearLabel})", fontWeight = FontWeight.Bold)
                androidx.compose.material3.TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide" else "Edit")
                }
            }
            Text("Editable so the app never goes stale. When HMRC changes figures each April, update them here.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)

            if (expanded) {
                var pa by remember(config) { mutableStateOf(config.personalAllowance.toString()) }
                var brl by remember(config) { mutableStateOf(config.basicRateLimit.toString()) }
                var art by remember(config) { mutableStateOf(config.additionalRateThreshold.toString()) }
                var br by remember(config) { mutableStateOf((config.basicRate * 100).toString()) }
                var hr by remember(config) { mutableStateOf((config.higherRate * 100).toString()) }
                var ar by remember(config) { mutableStateOf((config.additionalRate * 100).toString()) }
                var nipt by remember(config) { mutableStateOf(config.niPrimaryThreshold.toString()) }
                var niuel by remember(config) { mutableStateOf(config.niUpperEarningsLimit.toString()) }
                var nimain by remember(config) { mutableStateOf((config.niMainRate * 100).toString()) }
                var niadd by remember(config) { mutableStateOf((config.niAdditionalRate * 100).toString()) }
                var ssp by remember(config) { mutableStateOf(config.sspWeeklyRate.toString()) }
                var sspPct by remember(config) { mutableStateOf((config.sspPercentOfAwe * 100).toString()) }

                NumField("Personal allowance (£/yr)", pa) { pa = it }
                NumField("Basic rate limit (£/yr taxable)", brl) { brl = it }
                NumField("Additional rate threshold (£/yr)", art) { art = it }
                NumField("Basic rate (%)", br) { br = it }
                NumField("Higher rate (%)", hr) { hr = it }
                NumField("Additional rate (%)", ar) { ar = it }
                HorizontalDivider()
                NumField("NI primary threshold (£/yr)", nipt) { nipt = it }
                NumField("NI upper earnings limit (£/yr)", niuel) { niuel = it }
                NumField("NI main rate (%)", nimain) { nimain = it }
                NumField("NI additional rate (%)", niadd) { niadd = it }
                HorizontalDivider()
                NumField("SSP weekly rate (£)", ssp) { ssp = it }
                NumField("SSP cap (% of avg weekly earnings)", sspPct) { sspPct = it }

                Button(
                    onClick = {
                        onSave(
                            config.copy(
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
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save rates") }
                OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                    Text("Reset to 2026/27 defaults")
                }
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun schemeLabel(s: PensionScheme): String = when (s) {
    PensionScheme.NET_PAY_ARRANGEMENT -> "Net pay arrangement (before tax)"
    PensionScheme.RELIEF_AT_SOURCE -> "Relief at source (after tax)"
    PensionScheme.SALARY_SACRIFICE -> "Salary sacrifice (before tax & NI)"
    PensionScheme.NONE -> "No pension"
}
