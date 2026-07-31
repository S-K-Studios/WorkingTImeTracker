package com.worktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.worktracker.domain.LeaveSummary
import com.worktracker.domain.PeriodSummary
import com.worktracker.util.Format

@Composable
fun EstimateBanner(taxYearLabel: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Info, contentDescription = null)
            Text(
                "Tax, NI, holiday & sick pay are estimates ($taxYearLabel rates), not a payslip. " +
                    "Real figures depend on your live tax code and payroll history.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun StatLine(label: String, value: String, bold: Boolean = false, negative: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(
            (if (negative) "− " else "") + value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (negative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun LeaveCard(leave: LeaveSummary, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Annual leave", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Leave year: ${Format.shortDay(leave.yearRange.startEpochDay)} → " +
                    Format.shortDay(leave.yearRange.endEpochDayExclusive - 1),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline
            )
            Spacer(Modifier.height(4.dp))
            StatLine("Entitlement", Format.days(leave.entitlementDays))
            StatLine("Taken", "${Format.days(leave.takenDays.toDouble())} (${Format.hours(leave.takenHours)})")
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            StatLine("Remaining", Format.days(leave.remainingDays), bold = true)
        }
    }
}

@Composable
fun SummaryCard(title: String, subtitle: String, s: PeriodSummary, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(4.dp))

            StatLine("Expected hours", Format.hours(s.expectedHours))
            StatLine("Worked (confirmed)", Format.hours(s.workedHours))
            if (s.pendingHours > 0.0) StatLine("To confirm", Format.hours(s.pendingHours))
            if (s.annualLeaveHours > 0.0) StatLine("Annual leave", Format.hours(s.annualLeaveHours))
            if (s.bankHolidayHours > 0.0) StatLine("Bank holiday", Format.hours(s.bankHolidayHours))
            if (s.sickDays > 0) StatLine("Sick days", s.sickDays.toString())

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            StatLine("Gross pay", Format.money(s.gross))
            if (s.ssp > 0.0) StatLine("  incl. SSP", Format.money(s.ssp))
            StatLine("Income Tax", Format.money(s.incomeTax), negative = true)
            StatLine("National Insurance", Format.money(s.nationalInsurance), negative = true)
            if (s.pension > 0.0) StatLine("Pension", Format.money(s.pension), negative = true)
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            StatLine("Take-home", Format.money(s.takeHome), bold = true)
        }
    }
}
