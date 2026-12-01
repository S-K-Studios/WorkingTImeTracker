package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.domain.DayInputRules
import com.worktracker.domain.ShiftTimes
import com.worktracker.util.Dates
import com.worktracker.util.Format

private val TYPE_ORDER = listOf(
    RecordType.WORKED, RecordType.ANNUAL_LEAVE, RecordType.SICK,
    RecordType.BANK_HOLIDAY, RecordType.INDUCTION
)

private fun typeLabel(t: RecordType) = when (t) {
    RecordType.WORKED -> "Worked"
    RecordType.ANNUAL_LEAVE -> "Annual leave"
    RecordType.SICK -> "Sick"
    RecordType.BANK_HOLIDAY -> "Bank holiday"
    RecordType.INDUCTION -> "Induction"
}

@Composable
fun EditDayScreen(vm: AppViewModel, epochDay: Long, onDone: () -> Unit) {
    val rota by vm.currentRota.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val taxConfigSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val expected = rota.expectedFor(epochDay)

    var loaded by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(RecordType.WORKED) }
    var hoursText by remember { mutableStateOf("") }
    var breakText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var hadRecord by remember { mutableStateOf(false) }
    var loadedRecord by remember { mutableStateOf<DayRecord?>(null) }
    val showUndo = com.worktracker.LocalSnackbar.current
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val allowanceCfg = settings.allowances
    var nightShift by remember { mutableStateOf(false) }
    var extraText by remember { mutableStateOf("") }
    var extraLabel by remember { mutableStateOf("") }
    var appliedCustom by remember { mutableStateOf(listOf<String>()) }
    var startMinute by remember { mutableStateOf(ShiftTimes.UNSET) }
    var finishMinute by remember { mutableStateOf(ShiftTimes.UNSET) }
    var timesExpanded by rememberSaveable { mutableStateOf(false) }
    // Start + finish drive the hours field (overnight shifts cross midnight); editing hours by hand is still allowed.
    fun syncHours() {
        ShiftTimes.grossHours(startMinute, finishMinute)?.let { hoursText = Format.plain(it) }
    }

    LaunchedEffect(epochDay) {
        val existing = vm.getDay(epochDay)
        loadedRecord = existing
        if (existing != null) {
            hadRecord = true
            type = existing.recordType
            hoursText = Format.plain(existing.hours)
            breakText = existing.breakMinutes.toString()
            note = existing.note
            rateText = existing.rateOverride?.let { Format.plain(it) } ?: ""
            nightShift = existing.nightShift
            extraText = if (existing.extraPay > 0.0) Format.plain(existing.extraPay) else ""
            extraLabel = existing.extraLabel
            appliedCustom = com.worktracker.pay.AllowanceConfig.decodeNames(existing.customAllowances)
            startMinute = existing.startMinute.takeIf { ShiftTimes.isValid(it) } ?: ShiftTimes.UNSET
            finishMinute = existing.finishMinute.takeIf { ShiftTimes.isValid(it) } ?: ShiftTimes.UNSET
            timesExpanded = ShiftTimes.expandedByDefault(existing)
        } else {
            hoursText = Format.plain(if (expected > 0.0) expected else 0.0)
        }
        loaded = true
    }
    if (!loaded) return

    IosScreen(title = Format.day(epochDay)) {
        SectionFooter(
            if (expected > 0.0) "Scheduled: ${Format.hours(expected)} expected"
            else "Non-working day in your schedule"
        )
        Spacer(Modifier.height(6.dp))

        InsetGroup(
            header = "Type",
            rows = TYPE_ORDER.map { t -> { SelectionRow(typeLabel(t), t == type) { type = t } } }
        )

        Spacer(Modifier.height(6.dp))

        val fieldRows = buildList<@Composable () -> Unit> {
            if (type != RecordType.SICK) {
                add {
                    FieldRow(
                        if (type == RecordType.WORKED) "Hours worked" else "Paid hours",
                        hoursText, {
                            hoursText = it.filter { c -> c.isDigit() || c == '.' }
                            // Hand-edited hours: recorded clock times no longer describe the shift.
                            if (startMinute != ShiftTimes.UNSET || finishMinute != ShiftTimes.UNSET) { startMinute = ShiftTimes.UNSET; finishMinute = ShiftTimes.UNSET }
                        },
                        KeyboardType.Decimal
                    )
                }
            }
            if (type == RecordType.WORKED) {
                add {
                    FieldRow("Hourly rate override (optional)", rateText,
                        { rateText = it.filter { c -> c.isDigit() || c == '.' } }, KeyboardType.Decimal)
                }
            }
            add { FieldRow("Note (optional)", note, { note = it }) }
        }
        InsetGroup(rows = fieldRows)

        if (type == RecordType.WORKED) {
            val hoursNow = DayInputRules.parseHours(hoursText)
            ShiftTimesSection(
                expanded = timesExpanded, onToggle = { timesExpanded = !timesExpanded },
                startMinute = startMinute, finishMinute = finishMinute,
                onStart = { startMinute = it; syncHours() },
                onFinish = { finishMinute = it; syncHours() },
                onClearTimes = { startMinute = ShiftTimes.UNSET; finishMinute = ShiftTimes.UNSET },
                breakText = breakText, onBreakText = { breakText = it },
                netHours = hoursNow?.let { ShiftTimes.netFromHours(it, DayInputRules.parseBreakMinutes(breakText, it)) }
            )
        }

        // Optional allowances for this shift: night flag, ticked custom allowances, ad-hoc extra £.
        if (type == RecordType.WORKED) {
            Spacer(Modifier.height(6.dp))
            val rows = buildList<@Composable () -> Unit> {
                if (allowanceCfg.night.enabled) add { SwitchRow("Night shift", nightShift) { nightShift = it } }
                allowanceCfg.custom.forEach { a ->
                    add {
                        SwitchRow(a.name, a.name in appliedCustom) {
                            appliedCustom = if (it) appliedCustom + a.name else appliedCustom - a.name
                        }
                    }
                }
                add {
                    FieldRow("Ad-hoc extra pay for this shift (£, optional)", extraText,
                        { extraText = it.filter { c -> c.isDigit() || c == '.' } }, KeyboardType.Decimal)
                }
                add { FieldRow("Extra pay label (optional)", extraLabel, { extraLabel = it.take(40) }) }
            }
            InsetGroup(
                header = "Allowances",
                footer = if (Dates.mondayIndex(epochDay) == 6 && allowanceCfg.sunday.enabled) "Sunday premium applies automatically." else null,
                rows = rows
            )
        }

        if (type == RecordType.SICK) {
            SectionFooter("Sick pay is estimated as Statutory Sick Pay (${taxConfigSet.forEpochDay(epochDay).taxYearLabel}), spread across your working days.")
        }

        val parsedHours = if (type == RecordType.SICK) expected else DayInputRules.parseHours(hoursText)
        if (parsedHours == null) SectionFooter("Enter hours as a number, e.g. 7.5")
        else if (type != RecordType.SICK && DayInputRules.exceedsMaxHours(hoursText)) SectionFooter("Hours are capped at 24 per day.")

        Spacer(Modifier.height(20.dp))
        ContentPadding {
            PrimaryButton("Save", enabled = parsedHours != null, onClick = {
                val hours = parsedHours ?: return@PrimaryButton
                vm.upsert(
                    DayRecord(
                        jobId = currentJobId, epochDay = epochDay, type = type.name, hours = hours, confirmed = true,
                        note = note.trim(),
                        rateOverride = if (type == RecordType.WORKED) DayInputRules.parseRate(rateText) else null,
                        breakMinutes = if (type == RecordType.WORKED) DayInputRules.parseBreakMinutes(breakText, hours) else 0,
                        nightShift = type == RecordType.WORKED && nightShift,
                        extraPay = if (type == RecordType.WORKED) (extraText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100000.0) else 0.0,
                        extraLabel = if (type == RecordType.WORKED) extraLabel.trim() else "",
                        customAllowances = if (type == RecordType.WORKED)
                            com.worktracker.pay.AllowanceConfig.encodeNames(appliedCustom) else "",
                        startMinute = if (type == RecordType.WORKED && ShiftTimes.isValid(startMinute) && ShiftTimes.isValid(finishMinute)) startMinute else ShiftTimes.UNSET,
                        finishMinute = if (type == RecordType.WORKED && ShiftTimes.isValid(startMinute) && ShiftTimes.isValid(finishMinute)) finishMinute else ShiftTimes.UNSET
                    )
                )
                onDone()
            })
        }

        Spacer(Modifier.height(10.dp))
        if (hadRecord) {
            ContentPadding {
                PlainButton("Clear this day", onClick = {
                    val toRestore = loadedRecord
                    vm.clearDay(epochDay)
                    if (toRestore != null) showUndo("Day cleared") { vm.upsert(toRestore) }
                    onDone()
                }, destructive = true)
            }
            Spacer(Modifier.height(10.dp))
        }
        ContentPadding { PlainButton("Cancel", onClick = onDone) }
    }
}
