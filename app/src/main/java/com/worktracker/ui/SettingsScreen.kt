package com.worktracker.ui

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.data.Job
import com.worktracker.pay.AgeBand
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionBasis
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.StudentLoanPlan
import com.worktracker.pay.TaxBasis
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, onDeleteAllData: () -> Unit) {
    val ios = LocalIos.current
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val currentJobObj by vm.currentJob.collectAsStateWithLifecycle()
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val currentName = jobs.firstOrNull { it.id == currentJobId }?.displayName ?: "—"

    IosScreen(title = "Settings") {
        JobsSection(vm)
        SectionHeader("$currentName · settings")
        StartDateSection(settings, vm::updateCurrentJobSettings)
        SectionBox { ScheduleSection(currentJobObj, vm::updateCurrentJobRota) }
        SectionBox { PaySection(settings, vm::updateCurrentJobSettings, configSet.forToday()) }
        SectionBox { PayslipSettingsSection(vm) }
        SectionBox { AllowanceSettingsSection(vm) }
        SectionBox { LeaveSettingsSection(settings, vm::updateCurrentJobSettings) }
        SectionBox { RemindersSection(vm) }
        SectionBox { SecuritySection(vm) }
        SectionBox { RateTablesSection(configSet, vm::updateTaxConfig, vm::resetTaxConfig) }
        SectionBox { BackupSection(vm) }
        SectionBox { DiagnosticsSection() }
        Spacer(Modifier.height(20.dp))
        ContentPadding { PlainButton("Delete all data", onClick = onDeleteAllData, destructive = true) }
        SectionFooter(SettingsOutlines.DELETE_ALL)
        SectionFooter(
            "Changes save automatically. Fully offline — no ads, no tracking, no account. Your data " +
                "stays on this device. Tax, NI and absence figures are estimates based on the editable " +
                "rate tables (${configSet.forToday().taxYearLabel} and later)."
        )
        val ctx = LocalContext.current
        val version = remember {
            runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
        }
        ContentPadding {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                AppLogoMark(size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text("Work Time Tracker v$version · SK Studios (Personal Use Only)",
                    style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            }
        }
    }
}

@Composable
private fun JobsSection(vm: AppViewModel) {
    val ios = LocalIos.current
    val showUndo = com.worktracker.LocalSnackbar.current
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val allRecords by vm.allRecords.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val rota by vm.currentRota.collectAsStateWithLifecycle()
    var addOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var holidaysOpen by remember { mutableStateOf(false) }
    val current = jobs.firstOrNull { it.id == currentJobId }

    InsetGroup(
        header = "Jobs · ${SettingsOutlines.jobs(jobs, current)}",
        footer = "Each job has its own schedule, pay and records. Pick one to view and edit it.",
        rows = buildList<@Composable () -> Unit> {
            jobs.forEach { job ->
                add { SelectionRow(job.displayName, job.id == currentJobId, subtitle = SettingsOutlines.jobRow(job)) { vm.setCurrentJob(job.id) } }
            }
            add { NavRow("Add a job", subtitle = SettingsOutlines.ADD_JOB, titleColor = ios.blue, showChevron = false) { addOpen = true } }
            add { NavRow("Edit job title & company", subtitle = SettingsOutlines.editJob(current), titleColor = ios.blue, showChevron = false) { renameOpen = true } }
            add { NavRow("Fill bank holidays…", subtitle = SettingsOutlines.FILL_HOLIDAYS, titleColor = ios.blue, showChevron = false) { holidaysOpen = true } }
            add { NavRow("Clear this job's records", subtitle = SettingsOutlines.CLEAR_RECORDS, titleColor = ios.orange, showChevron = false) { clearOpen = true } }
            if (jobs.size > 1) add { NavRow("Delete current job", subtitle = SettingsOutlines.DELETE_JOB, titleColor = ios.red, showChevron = false) { deleteOpen = true } }
        }
    )

    if (holidaysOpen) {
        BankHolidayFillDialog(
            onDismiss = { holidaysOpen = false },
            onFill = { nation ->
                holidaysOpen = false
                val job = current ?: return@BankHolidayFillDialog
                val taxYearStart = com.worktracker.pay.TaxConfigSet.ukTaxYearStart(com.worktracker.util.Dates.today())
                val dates = com.worktracker.domain.BankHolidays.forTaxYear(taxYearStart, nation).map { it.toEpochDay() }
                val existingDays = allRecords.filter { it.jobId == job.id }.map { it.epochDay }.toSet()
                val toAdd = dates.filter { it !in existingDays && rota.expectedFor(it) > 0.0 }
                if (toAdd.isEmpty()) return@BankHolidayFillDialog
                val records = toAdd.map { day ->
                    com.worktracker.data.DayRecord(job.id, day, com.worktracker.data.RecordType.BANK_HOLIDAY.name, rota.expectedFor(day), confirmed = true)
                }
                vm.restoreRecords(records)
                showUndo("Added ${records.size} bank holiday(s)") { vm.removeRecords(toAdd) }
            }
        )
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Clear this job's records?") },
            text = { Text("This deletes all recorded days for \"${current?.displayName}\" but keeps the job and its settings.") },
            confirmButton = {
                TextButton(onClick = {
                    clearOpen = false
                    val toRestore = allRecords.filter { it.jobId == current?.id }
                    val jobName = current?.displayName ?: "job"
                    vm.clearCurrentJobRecords()
                    if (toRestore.isNotEmpty()) showUndo("Cleared ${toRestore.size} record(s) for \"$jobName\"") { vm.restoreRecords(toRestore) }
                }) { Text("Clear records") }
            },
            dismissButton = { TextButton(onClick = { clearOpen = false }) { Text("Cancel") } }
        )
    }

    if (addOpen) JobIdentityDialog("Add a job", "", "") { t, c -> addOpen = false; if (t != null) vm.addJob(t, c) }
    if (renameOpen) {
        val current = jobs.firstOrNull { it.id == currentJobId }
        JobIdentityDialog("Edit job", current?.jobTitle ?: "", current?.company ?: "") { t, c ->
            renameOpen = false; if (t != null && current != null) vm.updateJobIdentity(current.id, t, c)
        }
    }
    if (deleteOpen) {
        val current = jobs.firstOrNull { it.id == currentJobId }
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text("Delete job?") },
            text = { Text("This permanently deletes \"${current?.displayName}\" and all of its records.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteOpen = false
                    current?.let { job ->
                        val records = allRecords.filter { it.jobId == job.id }
                        vm.deleteJob(job.id)
                        showUndo("Deleted \"${job.displayName}\"") { vm.restoreJob(job, records) }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteOpen = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BankHolidayFillDialog(onDismiss: () -> Unit, onFill: (com.worktracker.pay.UkNation) -> Unit) {
    var nation by remember { mutableStateOf(com.worktracker.pay.UkNation.ENGLAND_WALES) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fill bank holidays") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    "Adds this tax year's bank holidays as confirmed days, using your scheduled hours " +
                        "for each date. Only fills days you don't already have a record for.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                com.worktracker.pay.UkNation.entries.forEach { n ->
                    SelectionRow(n.label, n == nation) { nation = n }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onFill(nation) }) { Text("Fill") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun JobIdentityDialog(title: String, initialTitle: String, initialCompany: String, onDone: (String?, String) -> Unit) {
    var jobTitle by remember { mutableStateOf(initialTitle) }
    var company by remember { mutableStateOf(initialCompany) }
    AlertDialog(
        onDismissRequest = { onDone(null, "") },
        title = { Text(title) },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it.take(60) },
                    label = { Text("Job title") }, singleLine = true)
                OutlinedTextField(value = company, onValueChange = { company = it.take(60) },
                    label = { Text("Company") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(jobTitle.trim(), company.trim()) }, enabled = jobTitle.isNotBlank() || company.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { onDone(null, "") }) { Text("Cancel") } }
    )
}

@Composable
private fun TextPromptDialog(title: String, label: String, initial: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }, enabled = text.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } }
    )
}

@Composable
private fun StartDateSection(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current
    val start = settings.workStartEpochDay
    fun openPicker() {
        val base = if (start > 0L) java.time.LocalDate.ofEpochDay(start) else java.time.LocalDate.now()
        android.app.DatePickerDialog(
            context,
            { _, y, m, d -> onSave(settings.copy(workStartEpochDay = java.time.LocalDate.of(y, m + 1, d).toEpochDay())) },
            base.year, base.monthValue - 1, base.dayOfMonth
        ).show()
    }
    InsetGroup(
        header = "Employment",
        footer = "Days before your start date aren't pre-filled from the schedule, so past years stay empty.",
        rows = buildList<@Composable () -> Unit> {
            add { NavRow("Work start date", subtitle = SettingsOutlines.startDate(start), value = if (start > 0L) Format.day(start) else "Not set", onClick = ::openPicker) }
            if (start > 0L) add { NavRow("Clear start date", subtitle = "Go back to pre-filling every past day", titleColor = ios.red, showChevron = false) { onSave(settings.copy(workStartEpochDay = 0L)) } }
        }
    )
}

@Composable
private fun ScheduleSection(job: Job?, onSaveRota: (List<WeeklySchedule>, Long) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Weekly schedule", expanded, subtitle = SettingsOutlines.schedule(job)) { expanded = !expanded }
    if (job == null) return
    AnimatedSection(expanded) {
    val context = LocalContext.current

    var patternLength by remember(job.id) { mutableStateOf(job.rotationWeeks.coerceIn(1, 4)) }
    val weekFields = remember(job.id) {
        (1..4).map { n -> job.scheduleWeek(n).hours.map { mutableStateOf(Format.plain(it)) } }
    }
    var weekTab by rememberSaveable(job.id) { mutableStateOf(0) }
    var anchor by remember(job.id) {
        mutableStateOf(if (job.rotationAnchorEpochDay > 0L) job.rotationAnchorEpochDay else job.workStartEpochDay)
    }

    fun save() {
        val weeks = (0 until patternLength).map { i ->
            WeeklySchedule(weekFields[i].map { it.value.toDoubleOrNull() ?: 0.0 })
        }
        onSaveRota(weeks, anchor)
    }

    fun openAnchorPicker() {
        val base = if (anchor > 0L) java.time.LocalDate.ofEpochDay(anchor) else java.time.LocalDate.now()
        android.app.DatePickerDialog(
            context,
            { _, y, m, d -> anchor = java.time.LocalDate.of(y, m + 1, d).toEpochDay(); save() },
            base.year, base.monthValue - 1, base.dayOfMonth
        ).show()
    }

    Spacer(Modifier.height(4.dp))
    ContentPadding {
        PatternLengthSetting(patternLength) {
            patternLength = it
            if (weekTab > patternLength - 1) weekTab = 0
            save()
        }
    }
    Spacer(Modifier.height(8.dp))

    if (patternLength > 1) {
        ContentPadding {
            SegmentedControl((1..patternLength).map { "Week $it" }, weekTab) { weekTab = it }
        }
        Spacer(Modifier.height(8.dp))
    }

    InsetGroup(
        footer = if (patternLength == 1) "Expected hours per day. This pattern repeats every week — 0 = a non-working day."
        else "Expected hours for Week ${weekTab + 1} of the $patternLength-week pattern — 0 = a non-working day.",
        rows = WeeklySchedule.DAY_LABELS.mapIndexed { i, label ->
            {
                InlineFieldRow(dayName(label), weekFields[weekTab][i].value, KeyboardType.Decimal) {
                    weekFields[weekTab][i].value = num(it); save()
                }
            }
        }
    )

    if (patternLength > 1) {
        InsetGroup(
            footer = "Which week is \"Week 1\"? Pick any date that falls in it — used to work out which week applies today.",
            rows = listOf {
                NavRow("Week 1 falls on", subtitle = "Which date sits in Week 1 of the repeating pattern", value = if (anchor > 0L) Format.day(anchor) else "This week", onClick = ::openAnchorPicker)
            }
        )
    }
    }
}

@Composable
private fun PaySection(settings: PaySettings, onSave: (PaySettings) -> Unit, config: TaxYearConfig) {
    val ios = LocalIos.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Pay", expanded, subtitle = SettingsOutlines.pay(settings)) { expanded = !expanded }
    AnimatedSection(expanded) {
    var rate by remember { mutableStateOf(Format.plain(settings.hourlyRate)) }
    var code by remember { mutableStateOf(settings.taxCode) }
    var ot by remember { mutableStateOf(Format.plain(settings.overtimeMultiplier)) }
    var weekendMult by remember { mutableStateOf(Format.plain(settings.weekendMultiplier)) }
    var bankHolMult by remember { mutableStateOf(Format.plain(settings.bankHolidayMultiplier)) }
    var pct by remember { mutableStateOf(Format.plain(settings.pensionPercent)) }
    var scheme by remember { mutableStateOf(settings.pensionScheme) }
    var pensionBasis by remember { mutableStateOf(settings.pensionBasis) }
    var slPlan by remember { mutableStateOf(settings.studentLoanPlan) }
    var postgrad by remember { mutableStateOf(settings.hasPostgradLoan) }
    var ageBand by remember { mutableStateOf(settings.ageBand) }
    var taxBasis by remember { mutableStateOf(settings.taxBasis) }
    var bankHolidayNation by remember { mutableStateOf(settings.bankHolidayNation) }
    var niRate by remember { mutableStateOf(if (settings.employeeNiRate > 0.0) Format.plain(settings.employeeNiRate) else "") }

    fun save() = onSave(settings.copy(
        hourlyRate = rate.toDoubleOrNull() ?: settings.hourlyRate,
        taxCode = code.ifBlank { "1257L" },
        overtimeMultiplier = ot.toDoubleOrNull() ?: 1.0,
        weekendMultiplier = weekendMult.toDoubleOrNull() ?: 1.0,
        bankHolidayMultiplier = bankHolMult.toDoubleOrNull() ?: 1.0,
        bankHolidayNation = bankHolidayNation,
        pensionScheme = scheme,
        pensionPercent = pct.toDoubleOrNull() ?: 0.0,
        pensionBasis = pensionBasis,
        studentLoanPlan = slPlan,
        hasPostgradLoan = postgrad,
        ageBand = ageBand,
        taxBasis = taxBasis,
        employeeNiRate = niRate.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    ))

    InsetGroup(
        rows = listOf(
            { InlineFieldRow("Hourly rate (£)", rate, KeyboardType.Decimal) { rate = num(it); save() } },
            { InlineFieldRow("Tax code", code, KeyboardType.Text) { code = it.uppercase(); save() } },
            { InlineFieldRow("Overtime ×", ot, KeyboardType.Decimal) { ot = num(it); save() } }
        )
    )
    InsetGroup(
        header = "Income Tax basis",
        footer = if (taxBasis == TaxBasis.PERIOD)
            "Period: each week is taxed on its own, annualised in isolation. Simple and steady."
        else
            "Cumulative: tax is based on total pay so far this tax year, like most real payslips " +
                "— it self-corrects week to week and can show a refund after a quieter week.",
        rows = listOf(
            { SelectionRow("Period (default)", taxBasis == TaxBasis.PERIOD, subtitle = "Each week is taxed on its own") { taxBasis = TaxBasis.PERIOD; save() } },
            { SelectionRow("Cumulative", taxBasis == TaxBasis.CUMULATIVE, subtitle = "Based on total pay so far this tax year") { taxBasis = TaxBasis.CUMULATIVE; save() } }
        )
    )
    InsetGroup(
        footer = "Premium multiplier for scheduled Saturday/Sunday hours, alongside the Sunday and night allowances. " +
            "Overtime beyond your scheduled hours always uses the Overtime × rate, not these.",
        rows = listOf(
            { InlineFieldRow("Weekend ×", weekendMult, KeyboardType.Decimal) { weekendMult = num(it); save() } }
        )
    )
    InsetGroup(
        header = "Bank holidays",
        footer = "Region used for the Bank Holiday badge on your schedule and history, and for paydays that " +
            "fall on a bank holiday. Calendar covers 2026–2035 and works offline. Bank holiday × is the rate " +
            "uplift for bank holiday days (1 = no uplift).",
        rows = buildList<@Composable () -> Unit> {
            com.worktracker.pay.UkNation.entries.forEach { n ->
                add { SelectionRow(n.label, settings.bankHolidayRegion == n,
                    subtitle = if (n == com.worktracker.pay.UkNation.ENGLAND_WALES) "Default" else null) {
                    onSave(settings.copy(bankHolidayRegion = n))
                } }
            }
            add { SwitchRow("Pay before bank holidays", settings.paydaySkipBankHolidays,
                subtitle = "Monthly paydays and last working day move earlier past bank holidays as well as weekends") {
                onSave(settings.copy(paydaySkipBankHolidays = it))
            } }
            add { InlineFieldRow("Bank holiday ×", bankHolMult, KeyboardType.Decimal) { bankHolMult = num(it); save() } }
        }
    )
    InsetGroup(
        header = "Estimated take-home",
        footer = "Optional. Gross pay including allowances always stays the main figure; this adds an " +
            "estimate of Income Tax, employee NI and pension. Estimate only — never an official HMRC or " +
            "payroll figure. NI rate: leave blank for the standard rate.",
        rows = listOf(
            { SwitchRow("Show Estimated Take-Home", settings.showTakeHome,
                subtitle = "Uses your tax code, NI and pension % for this job") { onSave(settings.copy(showTakeHome = it)) } },
            { SwitchRow("Employee National Insurance", settings.employeeNiEnabled,
                subtitle = "Turn off if you don't pay Class 1 NI") { onSave(settings.copy(employeeNiEnabled = it)) } },
            { InlineFieldRow("NI rate (%)", niRate, KeyboardType.Decimal) { niRate = num(it); save() } }
        )
    )
    InsetGroup(
        header = "If you're required to work bank holidays",
        footer = "For shift/retail-style jobs: automatically applies Bank holiday × to WORKED days " +
            "that fall on this region's actual bank holidays, instead of the weekend rate. Leave " +
            "off if you get bank holidays off (mark those days \"Bank holiday\" type instead — " +
            "still paid, at Bank holiday ×, but not counted as worked).",
        rows = buildList<@Composable () -> Unit> {
            add { SelectionRow("Off", bankHolidayNation == null, subtitle = "Bank holidays are not treated as worked") { bankHolidayNation = null; save() } }
            com.worktracker.pay.UkNation.entries.forEach { n ->
                add { SelectionRow(n.label, bankHolidayNation == n) { bankHolidayNation = n; save() } }
            }
        }
    )
    val minWage = ageBand.minimumWage(config)
    val rateValue = rate.toDoubleOrNull() ?: settings.hourlyRate
    Spacer(Modifier.height(6.dp))
    ContentPadding {
        SegmentedControl(listOf("Under 18", "18–20", "21+"), ageBand.ordinal) {
            ageBand = AgeBand.entries[it]; save()
        }
    }
    if (rateValue > 0.0 && rateValue < minWage) {
        Text(
            "⚠ ${Format.money(rateValue)}/h is below the National Minimum Wage for this age band (${Format.money(minWage)}/h).",
            style = MaterialTheme.typography.bodySmall, color = ios.red,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )
    } else {
        SectionFooter("National Minimum/Living Wage for this age band: ${Format.money(minWage)}/h.")
    }
    InsetGroup(
        header = "Pension scheme",
        rows = PensionScheme.entries.map { s ->
            { SelectionRow(schemeLabel(s), s == scheme, subtitle = SettingsOutlines.pensionScheme(s)) { scheme = s; save() } }
        }
    )
    if (scheme != PensionScheme.NONE) {
        InsetGroup(rows = listOf {
            InlineFieldRow("Contribution (%)", pct, KeyboardType.Decimal) { pct = num(it); save() }
        })
        InsetGroup(
            footer = "Qualifying earnings is the standard auto-enrolment basis: % applies only to gross " +
                "between the lower and upper qualifying-earnings band, not full pay.",
            rows = listOf(
                {
                    SelectionRow("% of gross pay", pensionBasis == PensionBasis.GROSS) {
                        pensionBasis = PensionBasis.GROSS; save()
                    }
                },
                {
                    SelectionRow("% of qualifying earnings", pensionBasis == PensionBasis.QUALIFYING_EARNINGS) {
                        pensionBasis = PensionBasis.QUALIFYING_EARNINGS; save()
                    }
                }
            )
        )
    }
    InsetGroup(
        header = "Student loan",
        footer = "Repayments are estimated the same way as Income Tax — 9% above the plan threshold, " +
            "6% above the Postgraduate Loan threshold. Both can apply at once.",
        rows = listOf(
            { SelectionRow("No student loan", slPlan == StudentLoanPlan.NONE, subtitle = "No repayments deducted") { slPlan = StudentLoanPlan.NONE; save() } },
            { SelectionRow("Plan 1", slPlan == StudentLoanPlan.PLAN_1) { slPlan = StudentLoanPlan.PLAN_1; save() } },
            { SelectionRow("Plan 2", slPlan == StudentLoanPlan.PLAN_2) { slPlan = StudentLoanPlan.PLAN_2; save() } },
            { SelectionRow("Plan 4 (Scotland)", slPlan == StudentLoanPlan.PLAN_4) { slPlan = StudentLoanPlan.PLAN_4; save() } },
            { SelectionRow("Plan 5", slPlan == StudentLoanPlan.PLAN_5) { slPlan = StudentLoanPlan.PLAN_5; save() } }
        )
    )
    InsetGroup(rows = listOf {
        SwitchRow("Postgraduate Loan", postgrad, subtitle = SettingsOutlines.POSTGRAD) { postgrad = it; save() }
    })
    }
}

@Composable
private fun LeaveSettingsSection(settings: PaySettings, onSave: (PaySettings) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Annual leave", expanded, subtitle = SettingsOutlines.leave(settings)) { expanded = !expanded }
    AnimatedSection(expanded) {
    var days by remember { mutableStateOf(Format.plain(settings.leaveEntitlementDays)) }
    var month by remember { mutableStateOf(settings.leaveYearStartMonth.toString()) }
    var day by remember { mutableStateOf(settings.leaveYearStartDay.toString()) }
    fun save() = onSave(settings.copy(
        leaveEntitlementDays = days.toDoubleOrNull() ?: settings.leaveEntitlementDays,
        leaveYearStartMonth = (month.toIntOrNull() ?: 1).coerceIn(1, 12),
        leaveYearStartDay = (day.toIntOrNull() ?: 1).coerceIn(1, 31)
    ))
    InsetGroup(
        footer = "Statutory minimum is 5.6 weeks (28 days for a 5-day week).",
        rows = listOf(
            { InlineFieldRow("Entitlement (days)", days, KeyboardType.Decimal) { days = num(it); save() } },
            { InlineFieldRow("Leave year start month", month, KeyboardType.Number) { month = it.filter { c -> c.isDigit() }; save() } },
            { InlineFieldRow("Leave year start day", day, KeyboardType.Number) { day = it.filter { c -> c.isDigit() }; save() } }
        )
    )
    }
}

@Composable
private fun RemindersSection(vm: AppViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rem by vm.reminders.collectAsStateWithLifecycle()
    CollapsibleHeader("Reminders", expanded, subtitle = SettingsOutlines.reminders(rem)) { expanded = !expanded }
    AnimatedSection(expanded) {
    InsetGroup(
        footer = "On-device reminders only — no internet, no tracking.",
        rows = listOf(
            { SwitchRow("Daily: confirm today's hours", rem.dailyConfirm, subtitle = SettingsOutlines.REM_DAILY) { vm.updateReminders(rem.copy(dailyConfirm = it)) } },
            { SwitchRow("Weekly: confirm the week", rem.weeklyConfirm, subtitle = SettingsOutlines.REM_WEEKLY) { vm.updateReminders(rem.copy(weeklyConfirm = it)) } },
            { SwitchRow("Monthly: leave balance", rem.leaveReminder, subtitle = SettingsOutlines.REM_LEAVE) { vm.updateReminders(rem.copy(leaveReminder = it)) } }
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
    SectionFooter(SettingsOutlines.TEST_NOTIFICATION)
    }
}

@Composable
private fun SecuritySection(vm: AppViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    CollapsibleHeader("Security", expanded, subtitle = SettingsOutlines.security(appLockEnabled)) { expanded = !expanded }
    AnimatedSection(expanded) {
    InsetGroup(
        footer = "Require your device's Face/fingerprint unlock (or PIN) to open the app. " +
            "If your device has no screen lock set up, this has no effect.",
        rows = listOf {
            SwitchRow("Require unlock to open app", appLockEnabled, subtitle = SettingsOutlines.APP_LOCK) { vm.setAppLockEnabled(it) }
        }
    )
    }
}

@Composable
private fun RateTablesSection(configSet: TaxConfigSet, onSave: (TaxYearConfig) -> Unit, onReset: () -> Unit) {
    val ios = LocalIos.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Tax year rates", expanded, subtitle = SettingsOutlines.taxRates(configSet)) { expanded = !expanded }
    AnimatedSection(expanded) {
    val configs = configSet.configs
    if (configs.isEmpty()) return@AnimatedSection

    SectionFooter("Thresholds are frozen by HMRC through 2030/31, so those years share the same figures. " +
        "SSP for future years is provisional (carried forward). Future years are locked to prevent accidental edits.")

    var yearIndex by rememberSaveable { mutableStateOf(0) }
    val idx = yearIndex.coerceIn(0, configs.lastIndex)
    val config = configs[idx]
    Spacer(Modifier.height(6.dp))
    ContentPadding {
        SegmentedControl(configs.map { "${it.taxYearStart % 100}/${(it.taxYearStart + 1) % 100}" }, idx) { yearIndex = it }
    }

    val isFuture = config.taxYearStart > TaxConfigSet.ukTaxYearStart(com.worktracker.util.Dates.today())
    var unlocked by remember(config.taxYearStart) { mutableStateOf(false) }
    val editable = !isFuture || unlocked
    if (isFuture) {
        Spacer(Modifier.height(4.dp))
        InsetGroup(rows = listOf {
            NavRow(
                title = if (editable) "${config.taxYearLabel} unlocked for editing" else "${config.taxYearLabel} is locked (provisional)",
                value = if (editable) "Lock" else "Unlock",
                valueColor = ios.blue, showChevron = false, titleColor = if (editable) ios.label else ios.secondaryLabel
            ) { unlocked = !unlocked }
        })
    }
    Spacer(Modifier.height(6.dp))

    val pa = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.personalAllowance)) }
    val brl = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.basicRateLimit)) }
    val art = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.additionalRateThreshold)) }
    val br = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.basicRate * 100)) }
    val hr = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.higherRate * 100)) }
    val ar = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.additionalRate * 100)) }
    val nipt = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.niPrimaryThreshold)) }
    val niuel = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.niUpperEarningsLimit)) }
    val nimain = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.niMainRate * 100)) }
    val niadd = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.niAdditionalRate * 100)) }
    val ssp = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.sspWeeklyRate)) }
    val sspPct = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.sspPercentOfAwe * 100)) }
    val sl1 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.studentLoanPlan1Threshold)) }
    val sl2 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.studentLoanPlan2Threshold)) }
    val sl4 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.studentLoanPlan4Threshold)) }
    val sl5 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.studentLoanPlan5Threshold)) }
    val slRate = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.studentLoanRate * 100)) }
    val pg = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.postgradLoanThreshold)) }
    val pgRate = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.postgradLoanRate * 100)) }
    val qeLower = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.qualifyingEarningsLower)) }
    val qeUpper = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.qualifyingEarningsUpper)) }
    val nmwU18 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.nmwUnder18)) }
    val nmw1820 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.nmw18To20)) }
    val nmw21 = remember(config.taxYearStart) { mutableStateOf(Format.plain(config.nmw21Plus)) }

    fun d(s: String, fallback: Double) = s.toDoubleOrNull() ?: fallback
    fun save() = onSave(config.copy(
        personalAllowance = d(pa.value, config.personalAllowance),
        basicRateLimit = d(brl.value, config.basicRateLimit),
        additionalRateThreshold = d(art.value, config.additionalRateThreshold),
        basicRate = d(br.value, config.basicRate * 100) / 100,
        higherRate = d(hr.value, config.higherRate * 100) / 100,
        additionalRate = d(ar.value, config.additionalRate * 100) / 100,
        niPrimaryThreshold = d(nipt.value, config.niPrimaryThreshold),
        niUpperEarningsLimit = d(niuel.value, config.niUpperEarningsLimit),
        niMainRate = d(nimain.value, config.niMainRate * 100) / 100,
        niAdditionalRate = d(niadd.value, config.niAdditionalRate * 100) / 100,
        sspWeeklyRate = d(ssp.value, config.sspWeeklyRate),
        sspPercentOfAwe = d(sspPct.value, config.sspPercentOfAwe * 100) / 100,
        studentLoanPlan1Threshold = d(sl1.value, config.studentLoanPlan1Threshold),
        studentLoanPlan2Threshold = d(sl2.value, config.studentLoanPlan2Threshold),
        studentLoanPlan4Threshold = d(sl4.value, config.studentLoanPlan4Threshold),
        studentLoanPlan5Threshold = d(sl5.value, config.studentLoanPlan5Threshold),
        studentLoanRate = d(slRate.value, config.studentLoanRate * 100) / 100,
        postgradLoanThreshold = d(pg.value, config.postgradLoanThreshold),
        postgradLoanRate = d(pgRate.value, config.postgradLoanRate * 100) / 100,
        qualifyingEarningsLower = d(qeLower.value, config.qualifyingEarningsLower),
        qualifyingEarningsUpper = d(qeUpper.value, config.qualifyingEarningsUpper),
        nmwUnder18 = d(nmwU18.value, config.nmwUnder18),
        nmw18To20 = d(nmw1820.value, config.nmw18To20),
        nmw21Plus = d(nmw21.value, config.nmw21Plus)
    ))

    fun row(label: String, state: androidx.compose.runtime.MutableState<String>): @Composable () -> Unit = {
        if (editable) InlineFieldRow(label, state.value, KeyboardType.Decimal) { state.value = num(it); save() }
        else ValueRow(label, state.value)
    }

    InsetGroup(header = "Income tax · ${config.taxYearLabel}", rows = listOf(
        row("Personal allowance (£/yr)", pa), row("Basic rate limit (£/yr)", brl),
        row("Additional threshold (£/yr)", art), row("Basic rate (%)", br),
        row("Higher rate (%)", hr), row("Additional rate (%)", ar)
    ))
    InsetGroup(header = "National Insurance & SSP", rows = listOf(
        row("NI primary threshold (£/yr)", nipt), row("NI upper earnings (£/yr)", niuel),
        row("NI main rate (%)", nimain), row("NI additional rate (%)", niadd),
        row("SSP weekly rate (£)", ssp), row("SSP cap (% of AWE)", sspPct)
    ))
    InsetGroup(header = "Student loan", rows = listOf(
        row("Plan 1 threshold (£/yr)", sl1), row("Plan 2 threshold (£/yr)", sl2),
        row("Plan 4 threshold (£/yr)", sl4), row("Plan 5 threshold (£/yr)", sl5),
        row("Repayment rate (%)", slRate),
        row("Postgrad threshold (£/yr)", pg), row("Postgrad rate (%)", pgRate)
    ))
    InsetGroup(
        header = "Pension qualifying earnings",
        footer = "Used only when a job's pension is set to \"% of qualifying earnings\".",
        rows = listOf(row("Lower band (£/yr)", qeLower), row("Upper band (£/yr)", qeUpper))
    )
    InsetGroup(header = "National Minimum / Living Wage", rows = listOf(
        row("Under 18 (£/h)", nmwU18), row("18–20 (£/h)", nmw1820), row("21+ / NLW (£/h)", nmw21)
    ))
    Spacer(Modifier.height(10.dp))
    ContentPadding {
        PlainButton("Reset all years to defaults", onClick = {
            val def = TaxYearConfig()
            pa.value = Format.plain(def.personalAllowance); brl.value = Format.plain(def.basicRateLimit)
            art.value = Format.plain(def.additionalRateThreshold); br.value = Format.plain(def.basicRate * 100)
            hr.value = Format.plain(def.higherRate * 100); ar.value = Format.plain(def.additionalRate * 100)
            nipt.value = Format.plain(def.niPrimaryThreshold); niuel.value = Format.plain(def.niUpperEarningsLimit)
            nimain.value = Format.plain(def.niMainRate * 100); niadd.value = Format.plain(def.niAdditionalRate * 100)
            ssp.value = Format.plain(def.sspWeeklyRate); sspPct.value = Format.plain(def.sspPercentOfAwe * 100)
            sl1.value = Format.plain(def.studentLoanPlan1Threshold); sl2.value = Format.plain(def.studentLoanPlan2Threshold)
            sl4.value = Format.plain(def.studentLoanPlan4Threshold); sl5.value = Format.plain(def.studentLoanPlan5Threshold)
            slRate.value = Format.plain(def.studentLoanRate * 100)
            pg.value = Format.plain(def.postgradLoanThreshold); pgRate.value = Format.plain(def.postgradLoanRate * 100)
            qeLower.value = Format.plain(def.qualifyingEarningsLower); qeUpper.value = Format.plain(def.qualifyingEarningsUpper)
            nmwU18.value = Format.plain(def.nmwUnder18); nmw1820.value = Format.plain(def.nmw18To20); nmw21.value = Format.plain(def.nmw21Plus)
            onReset()
        })
    }
    }
}

@Composable
private fun BackupSection(vm: AppViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    CollapsibleHeader("Backup & restore", expanded, subtitle = SettingsOutlines.BACKUP) { expanded = !expanded }
    AnimatedSection(expanded) {
    val ios = LocalIos.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var encryptExport by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var pendingEncryptedContent by remember { mutableStateOf<String?>(null) }
    var importPassword by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var confirmContent by remember { mutableStateOf<String?>(null) }
    fun toast(m: String) = android.widget.Toast.makeText(context, m, android.widget.Toast.LENGTH_SHORT).show()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = vm.buildBackupJson()
                val content = if (encryptExport && exportPassword.isNotBlank())
                    com.worktracker.util.BackupCrypto.encrypt(json, exportPassword) else json
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            }.onSuccess { toast("Backup saved") }.onFailure { toast("Backup failed") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("empty")
            }.onSuccess { content ->
                if (com.worktracker.util.BackupCrypto.isEncrypted(content)) pendingEncryptedContent = content
                else confirmContent = content
            }.onFailure { toast("Restore failed: couldn't read file") }
        }
    }

    InsetGroup(
        footer = "Save all your data to a JSON file you control, or restore it on a new phone. Restoring replaces everything.",
        rows = listOf(
            { NavRow("Back up (export JSON)", subtitle = SettingsOutlines.BACKUP_EXPORT, titleColor = ios.blue, showChevron = false) { exportLauncher.launch("worktracker_backup.json") } },
            { NavRow("Restore (import JSON)", subtitle = SettingsOutlines.BACKUP_RESTORE, titleColor = ios.blue, showChevron = false) { importLauncher.launch(arrayOf("application/json", "*/*")) } }
        )
    )
    InsetGroup(
        footer = "Optional: encrypt the exported file with a password (AES-256), so it's unreadable " +
            "to anyone who gets hold of it without also knowing the password. You'll need the same " +
            "password to restore it. If you forget it, the backup can't be recovered.",
        rows = buildList<@Composable () -> Unit> {
            add { SwitchRow("Encrypt backup with a password", encryptExport, subtitle = SettingsOutlines.BACKUP_ENCRYPT) { encryptExport = it } }
            if (encryptExport) {
                add {
                    FieldRow("Password", exportPassword, { exportPassword = it }, KeyboardType.Password,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                }
            }
        }
    )

    if (pendingEncryptedContent != null) {
        AlertDialog(
            onDismissRequest = { pendingEncryptedContent = null; importPassword = ""; importError = null },
            title = { Text("Encrypted backup") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("This backup is password-protected. Enter the password to restore it.")
                    Spacer(Modifier.height(10.dp))
                    FieldRow("Password", importPassword, { importPassword = it; importError = null }, KeyboardType.Password,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    if (importError != null) {
                        Text(importError ?: "", style = MaterialTheme.typography.bodySmall, color = ios.red)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val encrypted = pendingEncryptedContent ?: return@TextButton
                    runCatching { com.worktracker.util.BackupCrypto.decrypt(encrypted, importPassword) }
                        .onSuccess {
                            confirmContent = it
                            pendingEncryptedContent = null; importPassword = ""; importError = null
                        }
                        .onFailure { importError = "Wrong password, or the file is corrupt." }
                }) { Text("Decrypt") }
            },
            dismissButton = {
                TextButton(onClick = { pendingEncryptedContent = null; importPassword = ""; importError = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmContent != null) {
        AlertDialog(
            onDismissRequest = { confirmContent = null },
            title = { Text("Restore backup?") },
            text = { Text("This replaces all data currently in the app with the backup file. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val content = confirmContent!!; confirmContent = null
                    scope.launch {
                        runCatching { vm.restoreFromJson(content) }
                            .onSuccess { toast("Data restored") }.onFailure { toast("Restore failed: invalid file") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmContent = null }) { Text("Cancel") } }
        )
    }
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
