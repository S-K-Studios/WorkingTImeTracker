package com.worktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import com.worktracker.data.Job
import com.worktracker.domain.DayCell
import com.worktracker.domain.DayStatus
import com.worktracker.domain.LeaveSummary
import com.worktracker.domain.PeriodSummary
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.Format

/** Horizontal chip selector for jobs, plus an "All jobs" combined option. */
@Composable
fun JobSwitcher(
    jobs: List<Job>,
    currentJobId: Long,
    combined: Boolean,
    onJob: (Long) -> Unit,
    onAll: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        jobs.forEach { job -> Chip(job.name, !combined && job.id == currentJobId) { onJob(job.id) } }
        Chip("All jobs", combined, onAll)
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val ios = LocalIos.current
    Box(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) ios.blue else ios.field)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium,
            color = if (selected) ios.onAccent else ios.label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun statusFor(cell: DayCell): Pair<String, Color> {
    val ios = LocalIos.current
    return when (cell.status) {
        DayStatus.WORKED_CONFIRMED -> {
            val brk = cell.record?.breakMinutes ?: 0
            ("Worked ${Format.hours(cell.paidHours)}" + if (brk > 0) " · ${brk}m break" else "") to ios.green
        }
        DayStatus.WORKED_PENDING -> "Expected ${Format.hours(cell.expectedHours)}" to ios.orange
        DayStatus.ANNUAL_LEAVE -> "Annual leave · ${Format.hours(cell.hours)}" to ios.blue
        DayStatus.SICK -> "Sick" to ios.red
        DayStatus.BANK_HOLIDAY -> "Bank holiday · ${Format.hours(cell.hours)}" to ios.purple
        DayStatus.INDUCTION -> "Induction · ${Format.hours(cell.hours)}" to ios.green
        DayStatus.REST -> "Rest day" to ios.secondaryLabel
    }
}

/** One day as a row inside an [InsetGroup]. */
@Composable
fun DayRowContent(
    cell: DayCell,
    isToday: Boolean,
    rate: Double,
    onClick: () -> Unit,
    onConfirm: (() -> Unit)? = null,
    /** Name of the bank holiday on this date in the chosen region, shown as a subtle badge. */
    bankHoliday: String? = null
) {
    val ios = LocalIos.current
    val (status, statusColor) = statusFor(cell)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .heightIn(min = 54.dp).padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    append(Format.shortDay(cell.epochDay))
                    if (isToday) withStyle(SpanStyle(color = ios.blue, fontWeight = FontWeight.SemiBold)) { append("  · Today") }
                },
                style = MaterialTheme.typography.bodyLarge, color = ios.label, fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(status, statusColor)
                if (bankHoliday != null && cell.status != DayStatus.BANK_HOLIDAY) {
                    Spacer(Modifier.width(6.dp))
                    StatusPill("Bank holiday", ios.purple)
                }
            }
            if (bankHoliday != null) {
                Text(bankHoliday, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            }
            if (cell.record?.note?.isNotBlank() == true) {
                Text(cell.record.note, style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
            }
        }
        when {
            cell.status == DayStatus.WORKED_PENDING && cell.expectedHours > 0.0 && onConfirm != null ->
                Text("Confirm", style = MaterialTheme.typography.bodyLarge, color = ios.blue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onConfirm)
                        .padding(horizontal = 8.dp).wrapContentHeight(Alignment.CenterVertically))
            cell.status == DayStatus.WORKED_CONFIRMED ->
                Text(Format.money(cell.paidHours * rate), style = MaterialTheme.typography.bodyLarge, color = ios.label,
                    fontWeight = FontWeight.SemiBold)
            else -> {}
        }
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = ios.tertiaryLabel)
    }
}

/** Pay summary as a grouped inset section. */
@Composable
fun SummarySection(header: String, footer: String?, s: PeriodSummary, showTakeHome: Boolean = true) {
    val ios = LocalIos.current
    val rows = buildList<@Composable () -> Unit> {
        add { ValueRow("Expected", Format.hours(s.expectedHours)) }
        add { ValueRow("Worked", Format.hours(s.workedHours), valueColor = ios.green) }
        if (s.pendingHours > 0.0) add { ValueRow("To confirm", Format.hours(s.pendingHours), valueColor = ios.orange) }
        if (s.annualLeaveHours > 0.0) add { ValueRow("Annual leave", Format.hours(s.annualLeaveHours)) }
        if (s.bankHolidayHours > 0.0) add { ValueRow("Bank holiday", Format.hours(s.bankHolidayHours)) }
        if (s.inductionHours > 0.0) add { ValueRow("Induction", Format.hours(s.inductionHours)) }
        if (s.sickDays > 0) add { ValueRow("Sick days", s.sickDays.toString()) }
        if (s.allowances > 0.0) {
            add { ValueRow("Base pay", Format.money(s.gross - s.allowances - s.ssp)) }
            add { ValueRow("Allowances (Sunday, night, extras)", Format.money(s.allowances)) }
        }
        add { ValueRow("Gross pay", Format.money(s.gross)) }
        if (s.ssp > 0.0) add { ValueRow("   including SSP", Format.money(s.ssp)) }
        if (showTakeHome) {
            add { ValueRow("Income Tax (est.)", "− ${Format.money(s.incomeTax)}", valueColor = ios.red) }
            add { ValueRow("National Insurance (est.)", "− ${Format.money(s.nationalInsurance)}", valueColor = ios.red) }
            if (s.pension > 0.0) add { ValueRow("Pension", "− ${Format.money(s.pension)}", valueColor = ios.red) }
            if (s.studentLoan > 0.0) add { ValueRow("Student loan (est.)", "− ${Format.money(s.studentLoan)}", valueColor = ios.red) }
            add { ValueRow("Estimated take-home", Format.money(s.takeHome), valueColor = ios.label, bold = true) }
        }
    }
    InsetGroup(header = header, footer = footer, rows = rows)
}

/** Compact tax-year-to-date earnings card. */
@Composable
fun TaxYearCard(s: PeriodSummary, taxYearLabel: String, showTakeHome: Boolean = true) {
    val ios = LocalIos.current
    InsetGroup(
        header = "Tax year to date · $taxYearLabel",
        rows = buildList<@Composable () -> Unit> {
            add { ValueRow("Worked", Format.hours(s.workedHours), valueColor = ios.green) }
            add { ValueRow("Gross pay", Format.money(s.gross), bold = !showTakeHome) }
            if (showTakeHome) {
                add { ValueRow("Deductions (est.)", "− ${Format.money(s.totalDeductions)}", valueColor = ios.red) }
                add { ValueRow("Estimated take-home", Format.money(s.takeHome), valueColor = ios.label, bold = true) }
            }
        }
    )
}

@Composable
fun LeaveSection(leave: LeaveSummary) {
    InsetGroup(
        header = "Annual leave",
        footer = "Leave year ${Format.shortDay(leave.yearRange.startEpochDay)} – ${Format.shortDay(leave.yearRange.endEpochDayExclusive - 1)}",
        rows = listOf(
            { ValueRow("Entitlement", Format.days(leave.entitlementDays)) },
            { ValueRow("Taken", "${Format.days(leave.takenDays.toDouble())} · ${Format.hours(leave.takenHours)}") },
            { ValueRow("Remaining", Format.days(leave.remainingDays), bold = true) }
        )
    )
}
