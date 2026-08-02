package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.LocalDate

private const val STEP_WELCOME = 0
private const val STEP_RATE = 1
private const val STEP_PATTERN = 2
private const val STEP_WEEKS_START = 3

@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current

    var rate by remember { mutableStateOf("12.21") }
    var patternLength by remember { mutableStateOf(1) }
    val weekFields = remember { (0 until 4).map { WeeklySchedule().hours.map { h -> mutableStateOf(Format.plain(h)) } } }
    var start by remember { mutableStateOf(0L) }
    var leaveDays by remember { mutableStateOf("28") }
    var showDisclaimer by remember { mutableStateOf(false) }

    val stepStartDate = STEP_WEEKS_START + patternLength
    val stepLeave = stepStartDate + 1
    val stepFinal = stepLeave + 1
    val totalSteps = stepFinal + 1
    var step by remember { mutableStateOf(STEP_WELCOME) }

    fun openStartPicker() {
        val base = if (start > 0L) LocalDate.ofEpochDay(start) else LocalDate.now()
        android.app.DatePickerDialog(
            context,
            { _, y, m, d -> start = LocalDate.of(y, m + 1, d).toEpochDay() },
            base.year, base.monthValue - 1, base.dayOfMonth
        ).show()
    }

    fun finish() {
        val weeks = (0 until patternLength).map { i ->
            WeeklySchedule(weekFields[i].map { it.value.toDoubleOrNull() ?: 0.0 })
        }
        val anchor = Dates.weekOf(if (start > 0L) start else Dates.today()).startEpochDay
        vm.completeOnboarding(
            hourlyRate = rate.toDoubleOrNull(),
            workStartEpochDay = start,
            weeks = weeks,
            anchorEpochDay = anchor,
            leaveEntitlementDays = leaveDays.toDoubleOrNull()
        )
        onDone()
    }

    IosScreen(title = if (step == STEP_WELCOME) "Welcome" else "Set up") {
        if (step > STEP_WELCOME) {
            Spacer(Modifier.height(2.dp))
            StepDots(total = totalSteps - 1, current = step - 1)
            Spacer(Modifier.height(14.dp))
        }

        when (step) {
            STEP_WELCOME -> WelcomeStep { step = STEP_RATE }
            STEP_RATE -> RateStep(
                rate = rate, onRate = { rate = it },
                onBack = { step = STEP_WELCOME }, onNext = { step = STEP_PATTERN }
            )
            STEP_PATTERN -> PatternStep(
                patternLength = patternLength, onChange = { patternLength = it },
                onBack = { step = STEP_RATE }, onNext = { step = STEP_WEEKS_START }
            )
            in STEP_WEEKS_START until stepStartDate -> {
                val weekIndex = step - STEP_WEEKS_START
                WeekHoursStep(
                    weekNumber = weekIndex + 1, totalWeeks = patternLength,
                    fields = weekFields[weekIndex],
                    onBack = { step = if (weekIndex == 0) STEP_PATTERN else step - 1 },
                    onNext = { step = if (weekIndex == patternLength - 1) stepStartDate else step + 1 }
                )
            }
            stepStartDate -> StartDateStep(
                start = start, onPick = ::openStartPicker, onClear = { start = 0L },
                onBack = { step = STEP_WEEKS_START + patternLength - 1 }, onNext = { step = stepLeave }
            )
            stepLeave -> LeaveStep(
                leaveDays = leaveDays, onChange = { leaveDays = it },
                onBack = { step = stepStartDate }, onNext = { step = stepFinal }
            )
            else -> FinalStep(
                rate = rate, patternLength = patternLength, start = start, leaveDays = leaveDays,
                onBack = { step = stepLeave }, onFinish = { showDisclaimer = true }
            )
        }
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Before you start") },
            text = {
                Text(
                    "All figures — Income Tax, National Insurance, pension, Statutory Sick Pay and " +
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

@Composable
private fun StepDots(total: Int, current: Int) {
    val ios = LocalIos.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(total) { i ->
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
private fun WelcomeStep(onNext: () -> Unit) {
    val ios = LocalIos.current
    Text(
        "Congratulations on the new job!",
        style = MaterialTheme.typography.titleLarge,
        color = ios.label,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "WorkTimeTracker records your hours and estimates your UK take-home pay. Let's get you set up — " +
            "it only takes a minute, and everything you enter is editable later in Settings.",
        style = MaterialTheme.typography.bodyLarge, color = ios.secondaryLabel,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
    Spacer(Modifier.height(20.dp))
    InsetGroup(
        header = "What you can do",
        rows = listOf(
            { FeatureRow("Track your hours", "Confirm or edit each day in seconds — schedule pre-filled for you.") },
            { FeatureRow("See your take-home pay", "Income Tax, NI, pension and sick pay estimated from current gov.uk rates.") },
            { FeatureRow("History & exports", "Week and month views, plus CSV / Excel export for payslips or records.") },
            { FeatureRow("100% private", "Fully offline. No account, no ads, no tracking — your data stays on this device.") }
        )
    )
    Spacer(Modifier.height(24.dp))
    ContentPadding { PrimaryButton("Let's get started", onClick = onNext) }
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
private fun StepScaffold(
    title: String,
    footer: String? = null,
    onBack: (() -> Unit)?,
    onNext: () -> Unit,
    nextLabel: String = "Continue",
    nextEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val ios = LocalIos.current
    Text(title, style = MaterialTheme.typography.titleLarge, color = ios.label,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
    Spacer(Modifier.height(14.dp))
    content()
    if (footer != null) SectionFooter(footer)
    Spacer(Modifier.height(24.dp))
    ContentPadding {
        Column {
            PrimaryButton(nextLabel, onClick = onNext, enabled = nextEnabled)
            if (onBack != null) {
                Spacer(Modifier.height(10.dp))
                PlainButton("Back", onClick = onBack)
            }
        }
    }
}

@Composable
private fun RateStep(rate: String, onRate: (String) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    StepScaffold(
        title = "What's your hourly rate?",
        footer = "Used to estimate your gross and take-home pay. You can override it on individual days later.",
        onBack = onBack, onNext = onNext,
        nextEnabled = rate.toDoubleOrNull()?.let { it > 0.0 } == true
    ) {
        InsetGroup(rows = listOf {
            FieldRow("Hourly rate (£)", rate, { onRate(it.filter { c -> c.isDigit() || c == '.' }) }, KeyboardType.Decimal)
        })
    }
}

@Composable
private fun PatternStep(patternLength: Int, onChange: (Int) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    StepScaffold(
        title = "Does your rota repeat weekly?",
        footer = if (patternLength == 1) "Most jobs work the same hours every week."
        else "You'll set each week's hours next — the pattern then repeats every $patternLength weeks.",
        onBack = onBack, onNext = onNext
    ) {
        ContentPadding {
            SegmentedControl(listOf("1 week", "2 weeks", "3 weeks", "4 weeks"), patternLength - 1) { onChange(it + 1) }
        }
    }
}

@Composable
private fun WeekHoursStep(
    weekNumber: Int,
    totalWeeks: Int,
    fields: List<MutableState<String>>,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    StepScaffold(
        title = if (totalWeeks == 1) "Your weekly hours" else "Week $weekNumber of $totalWeeks",
        footer = "Expected hours per day — 0 means a non-working day.",
        onBack = onBack, onNext = onNext,
        nextLabel = if (weekNumber == totalWeeks) "Continue" else "Next week"
    ) {
        InsetGroup(
            rows = WeeklySchedule.DAY_LABELS.mapIndexed { i, label ->
                {
                    InlineDayField(dayName(label), fields[i].value) { v ->
                        fields[i].value = v.filter { c -> c.isDigit() || c == '.' }
                    }
                }
            }
        )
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

@Composable
private fun StartDateStep(start: Long, onPick: () -> Unit, onClear: () -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    val ios = LocalIos.current
    StepScaffold(
        title = "When did you start? (optional)",
        footer = "Days before your start date won't be pre-filled, so past months stay empty.",
        onBack = onBack, onNext = onNext, nextLabel = "Continue"
    ) {
        InsetGroup(rows = buildList<@Composable () -> Unit> {
            add { NavRow("Work start date", value = if (start > 0L) Format.day(start) else "Not set", onClick = onPick) }
            if (start > 0L) add { NavRow("Clear start date", titleColor = ios.red, showChevron = false, onClick = onClear) }
        })
    }
}

@Composable
private fun LeaveStep(leaveDays: String, onChange: (String) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    StepScaffold(
        title = "Annual leave entitlement (optional)",
        footer = "Statutory minimum is 5.6 weeks — 28 days for a 5-day week. You can change this any time.",
        onBack = onBack, onNext = onNext, nextLabel = "Continue"
    ) {
        InsetGroup(rows = listOf {
            FieldRow("Entitlement (days)", leaveDays, { onChange(it.filter { c -> c.isDigit() || c == '.' }) }, KeyboardType.Decimal)
        })
    }
}

@Composable
private fun FinalStep(rate: String, patternLength: Int, start: Long, leaveDays: String, onBack: () -> Unit, onFinish: () -> Unit) {
    val ios = LocalIos.current
    Text("You're all set", style = MaterialTheme.typography.titleLarge, color = ios.label,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
    Spacer(Modifier.height(14.dp))
    InsetGroup(
        header = "Summary",
        footer = "Everything here is editable later in Settings.",
        rows = listOf(
            { ValueRow("Hourly rate", "£${rate.ifBlank { "0" }}") },
            { ValueRow("Pattern", if (patternLength == 1) "Repeats weekly" else "Repeats every $patternLength weeks") },
            { ValueRow("Start date", if (start > 0L) Format.day(start) else "Not set") },
            { ValueRow("Annual leave", "${leaveDays.ifBlank { "0" }} days") }
        )
    )
    Spacer(Modifier.height(24.dp))
    ContentPadding {
        Column {
            PrimaryButton("Get started", onClick = onFinish)
            Spacer(Modifier.height(10.dp))
            PlainButton("Back", onClick = onBack)
        }
    }
}
