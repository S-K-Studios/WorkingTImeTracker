package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.diag.CrashLogger
import com.worktracker.domain.PayPeriods
import com.worktracker.domain.PayslipConfig
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.LocalDate

private const val STEP_WELCOME = 0
private const val STEP_JOB = 1
private const val STEP_RATE = 2
private const val STEP_PATTERN = 3
private const val STEP_WEEKS_START = 4

/**
 * First-run setup. Every step uses the same full-height 3-zone layout:
 * pinned top header, a vertically balanced scrolling middle, and a pinned footer with the
 * primary action above the system navigation bar.
 */
@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit) {
    val context = LocalContext.current

    var jobTitle by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("12.21") }
    var patternLength by remember { mutableStateOf(1) }
    val weekFields = remember { (0 until 4).map { WeeklySchedule().hours.map { h -> mutableStateOf(Format.plain(h)) } } }
    var payslip by remember { mutableStateOf(PayslipConfig()) }
    var allowances by remember { mutableStateOf(AllowanceConfig()) }
    var start by remember { mutableStateOf(0L) }
    var leaveDays by remember { mutableStateOf("28") }
    var showDisclaimer by remember { mutableStateOf(false) }

    // Step order: Welcome, Job, Rate, Pattern, Week hours × N, Pay dates, Allowances, Details, Confirm.
    val stepPay = STEP_WEEKS_START + patternLength
    val stepAllow = stepPay + 1
    val stepDetails = stepAllow + 1
    val stepFinal = stepDetails + 1
    val totalSteps = stepFinal // numbered steps exclude Welcome
    var step by remember { mutableStateOf(STEP_WELCOME) }

    LaunchedEffect(step) { CrashLogger.currentScreen = "setup/step-$step" }

    fun openStartPicker() {
        try {
            val base = if (start > 0L) LocalDate.ofEpochDay(start) else LocalDate.now()
            android.app.DatePickerDialog(
                context,
                { _, y, m, d -> start = LocalDate.of(y, m + 1, d).toEpochDay() },
                base.year, base.monthValue - 1, base.dayOfMonth
            ).show()
        } catch (t: Throwable) {
            CrashLogger.get()?.record(t, fatal = false, screen = "setup/start-date")
        }
    }

    fun finish() {
        val weeks = (0 until patternLength).map { i ->
            WeeklySchedule(weekFields[i].map { (it.value.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 24.0) })
        }
        val anchor = Dates.weekOf(if (start > 0L) start else Dates.today()).startEpochDay
        vm.completeOnboarding(
            hourlyRate = rate.toDoubleOrNull(),
            workStartEpochDay = start,
            weeks = weeks,
            anchorEpochDay = anchor,
            leaveEntitlementDays = leaveDays.toDoubleOrNull(),
            payslip = payslip,
            allowances = allowances,
            jobTitle = jobTitle,
            company = company
        )
        onDone()
    }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val forward = targetState >= initialState
            (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { if (forward) it / 10 else -it / 10 }) togetherWith
                (fadeOut(tween(120)) + slideOutHorizontally(tween(200)) { if (forward) -it / 10 else it / 10 })
        },
        label = "setup-step"
    ) { shown ->
    val label = "Step $shown of $totalSteps"
    when (shown) {
        STEP_WELCOME -> SetupScaffold(
            stepLabel = null, step = 0, totalSteps = totalSteps,
            title = "Welcome — congratulations!",
            subtitle = "You're about to set up structured shift and payslip tracking. It takes about a minute, " +
                "and everything stays editable in Settings.",
            onBack = null, onNext = { step = STEP_JOB }, nextLabel = "Let's get started"
        ) { WelcomeContent(vm) }

        STEP_JOB -> SetupScaffold(
            label, shown, totalSteps, "Your job",
            "Each job keeps its own shifts, rate, allowances and payslips. You can add more jobs later in Settings.",
            onBack = { step = STEP_WELCOME }, onNext = { step = STEP_RATE }
        ) {
            InsetGroup(rows = listOf(
                { FieldRow("Job title (e.g. Care Assistant)", jobTitle, { jobTitle = it.take(60) }) },
                { FieldRow("Company (e.g. Sunrise Care Ltd)", company, { company = it.take(60) }) }
            ))
        }

        STEP_RATE -> SetupScaffold(
            label, shown, totalSteps, "What's your hourly rate?",
            "Used to estimate your gross and take-home pay. You can override it on individual days later.",
            onBack = { step = STEP_JOB }, onNext = { step = STEP_PATTERN },
            nextEnabled = rate.toDoubleOrNull()?.let { it > 0.0 } == true
        ) {
            InsetGroup(rows = listOf {
                FieldRow("Hourly rate (£)", rate, { rate = it.filter { c -> c.isDigit() || c == '.' } }, KeyboardType.Decimal)
            })
        }

        STEP_PATTERN -> SetupScaffold(
            label, shown, totalSteps, "How many weeks in your pattern?",
            "Pick 1 week if you work the same hours every week.",
            onBack = { step = STEP_RATE }, onNext = { step = STEP_WEEKS_START }
        ) { PatternCards(patternLength) { patternLength = it } }

        in STEP_WEEKS_START until stepPay -> {
            val weekIndex = (shown - STEP_WEEKS_START).coerceIn(0, 3)
            SetupScaffold(
                label, shown, totalSteps,
                if (patternLength == 1) "Your weekly hours" else "Week ${weekIndex + 1} of $patternLength",
                "Expected hours per day — 0 means a non-working day.",
                onBack = { step = if (weekIndex == 0) STEP_PATTERN else step - 1 },
                onNext = { step = if (weekIndex >= patternLength - 1) stepPay else step + 1 },
                nextLabel = if (weekIndex >= patternLength - 1) "Continue" else "Next week"
            ) {
                InsetGroup(rows = WeeklySchedule.DAY_LABELS.mapIndexed { i, dl ->
                    {
                        InlineDayField(dayName(dl), weekFields[weekIndex][i].value) { v ->
                            weekFields[weekIndex][i].value = v.filter { c -> c.isDigit() || c == '.' }
                        }
                    }
                })
            }
        }

        stepPay -> SetupScaffold(
            label, shown, totalSteps, "Payday & payroll cut-off",
            "Your pay is grouped by payslip period. Defaults are fine if you're unsure — change them any time.",
            onBack = { step = STEP_WEEKS_START + patternLength - 1 }, onNext = { step = stepAllow }
        ) { PayslipFields(payslip) { payslip = it } }

        stepAllow -> SetupScaffold(
            label, shown, totalSteps, "Extra pay (optional)",
            "Sunday premium, night allowance or your own allowances. Leave everything off to skip.",
            onBack = { step = stepPay }, onNext = { step = stepDetails },
            nextLabel = if (allowances.anyEnabled) "Continue" else "Skip"
        ) { AllowanceEditor(allowances) { allowances = it } }

        stepDetails -> SetupScaffold(
            label, shown, totalSteps, "A few details (optional)",
            "A start date keeps past months empty; leave sets your annual entitlement.",
            onBack = { step = stepAllow }, onNext = { step = stepFinal }
        ) {
            val ios = LocalIos.current
            InsetGroup(
                header = "Start date",
                rows = buildList<@Composable () -> Unit> {
                    add { NavRow("Work start date", value = if (start > 0L) Format.day(start) else "Not set", onClick = ::openStartPicker) }
                    if (start > 0L) add { NavRow("Clear start date", titleColor = ios.red, showChevron = false, onClick = { start = 0L }) }
                }
            )
            InsetGroup(
                header = "Annual leave",
                footer = "Statutory minimum is 5.6 weeks — 28 days for a 5-day week.",
                rows = listOf {
                    FieldRow("Entitlement (days)", leaveDays, { leaveDays = it.filter { c -> c.isDigit() || c == '.' } }, KeyboardType.Decimal)
                }
            )
        }

        else -> SetupScaffold(
            label, shown, totalSteps, "You're all set",
            "Check your pattern, payslip and pay summary. Everything is editable later in Settings.",
            onBack = { step = stepDetails }, onNext = { showDisclaimer = true }, nextLabel = "Complete Setup"
        ) {
            SummaryPreview(jobTitle, company, rate, patternLength, weekFields, payslip, allowances, start, leaveDays)
        }
    }
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Before you start") },
            text = {
                Text(
                    "All figures — Income Tax, National Insurance, pension, Statutory Sick Pay, allowances and " +
                        "annual leave — are estimates calculated from gov.uk guidance and rate tables. " +
                        "They are not a payslip and may not be fully accurate. Always check against your " +
                        "actual payslip."
                )
            },
            confirmButton = {
                TextButton(onClick = { showDisclaimer = false; finish() }) { Text("I understand") }
            }
        )
    }
}

/**
 * Full-viewport 3-zone scaffold: top header, middle (weight 1, content centred when short and
 * scrollable when long), bottom pinned actions. Safe-area and keyboard insets are applied once at
 * the root so nothing hides behind the navigation bar or IME.
 */
@Composable
private fun SetupScaffold(
    stepLabel: String?,
    step: Int,
    totalSteps: Int,
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    onNext: () -> Unit,
    nextLabel: String = "Continue",
    nextEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val ios = LocalIos.current
    Column(
        Modifier
            .fillMaxSize()
            .background(ios.groupedBackground)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        // Crash recovery banner: non-blocking, shown on the entry/setup screen only.
        CrashRecoveryBanner()

        // ---- Top zone ----
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)) {
            if (stepLabel != null) {
                StepDots(total = totalSteps, current = step - 1)
                Spacer(Modifier.height(10.dp))
                Text(stepLabel, style = MaterialTheme.typography.labelLarge, color = ios.secondaryLabel)
                Spacer(Modifier.height(4.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = ios.label, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ios.secondaryLabel)
        }

        // ---- Middle zone ----
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val minH = maxHeight
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minH)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
            ) { content() }
        }

        // ---- Bottom zone (pinned footer) ----
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp)) {
            PrimaryButton(nextLabel, onClick = onNext, enabled = nextEnabled, modifier = Modifier.heightIn(min = 56.dp))
            if (onBack != null) {
                Spacer(Modifier.height(10.dp))
                PlainButton("Back", onClick = onBack)
            }
        }
    }
}

@Composable
private fun StepDots(total: Int, current: Int) {
    val ios = LocalIos.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total.coerceAtLeast(1)) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (i <= current) ios.blue else ios.field)
            )
        }
    }
}

@Composable
private fun WelcomeContent(vm: AppViewModel) {
    val ios = LocalIos.current
    val notice by vm.wipeNotice.collectAsStateWithLifecycle()
    notice?.let { msg ->
        // Shown once after "Delete all data" so it's clear the wipe worked and you're back at the start.
        Column(
            Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .background(ios.green.copy(alpha = 0.16f)).padding(12.dp)
        ) {
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = ios.label)
            TextButton(onClick = { vm.dismissWipeNotice() }) { Text("OK") }
        }
    }
    InsetGroup(
        header = "Quick steps",
        rows = listOf(
            { FeatureRow("1 · Your job", "Job title and company — add more jobs any time.") },
            { FeatureRow("2 · Rate & rota", "Hourly rate and a 1–4 week working pattern.") },
            { FeatureRow("3 · Pay dates", "Weekly, bi-weekly, 4-weekly or monthly pay, with your cut-off rule.") },
            { FeatureRow("4 · Extras", "Optional Sunday, night and custom allowances.") },
            { FeatureRow("100% private", "Fully offline. No account, no ads, no tracking — data stays on this device.") }
        )
    )
}

@Composable
private fun FeatureRow(title: String, subtitle: String) {
    val ios = LocalIos.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = ios.label, fontWeight = FontWeight.Medium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
    }
}

@Composable
private fun InlineDayField(label: String, value: String, onChange: (String) -> Unit) {
    val ios = LocalIos.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ios.label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        IosField(value, onChange, "", Modifier.width(90.dp), KeyboardType.Decimal)
    }
}

private fun dayName(short: String) = when (short) {
    "Mon" -> "Monday"; "Tue" -> "Tuesday"; "Wed" -> "Wednesday"; "Thu" -> "Thursday"
    "Fri" -> "Friday"; "Sat" -> "Saturday"; else -> "Sunday"
}

/** Live "Pattern, Payslip & Pay Summary" preview on the confirmation step. */
@Composable
private fun SummaryPreview(
    jobTitle: String,
    company: String,
    rate: String,
    patternLength: Int,
    weekFields: List<List<MutableState<String>>>,
    payslip: PayslipConfig,
    allowances: AllowanceConfig,
    start: Long,
    leaveDays: String
) {
    val hourly = rate.toDoubleOrNull() ?: 0.0
    val weekHours = (0 until patternLength.coerceIn(1, 4)).map { i ->
        weekFields[i].sumOf { (it.value.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 24.0) }
    }
    val avgWeek = weekHours.average().let { if (it.isNaN()) 0.0 else it }
    val period = PayPeriods.periodContaining(Dates.today(), payslip)
    val periodWeeks = period.days / 7.0
    val baseHours = avgWeek * periodWeeks
    val basePay = baseHours * hourly

    InsetGroup(
        header = "Pattern",
        rows = buildList<@Composable () -> Unit> {
            add { StackedRow("Job", com.worktracker.data.Job.identityLabel(jobTitle, company).ifBlank { "Job 1" }) }
            add { ValueRow("Pattern", if (patternLength == 1) "1 week, repeats weekly" else "$patternLength weeks, repeating") }
            weekHours.forEachIndexed { i, h ->
                add { ValueRow(if (patternLength == 1) "Weekly hours" else "Week ${i + 1} hours", Format.hours(h)) }
            }
            add { ValueRow("Hourly rate", Format.money(hourly)) }
        }
    )
    InsetGroup(
        header = "Payslip",
        rows = listOf(
            { StackedRow("Pay cycle", payslip.summary()) },
            { ValueRow("Current period", "${Format.shortDay(period.start)} – ${Format.shortDay(period.endInclusive)}") },
            { ValueRow("Cut-off date", Format.day(period.endInclusive)) },
            { ValueRow("Days in period", "${period.days}") },
            { ValueRow("Payday", Format.day(period.payDate)) }
        )
    )
    InsetGroup(
        header = "Pay summary (estimate, before tax)",
        footer = "Scheduled hours only; allowances are added as you confirm shifts.",
        rows = listOf(
            { ValueRow("Base hours in period", Format.hours(baseHours)) },
            { ValueRow("Base pay", Format.money(basePay)) },
            { StackedRow("Allowances", allowanceSummary(allowances)) },
            { ValueRow("Start date / leave", (if (start > 0L) Format.day(start) else "Not set") + " · ${leaveDays.ifBlank { "0" }}d") }
        )
    )
}
