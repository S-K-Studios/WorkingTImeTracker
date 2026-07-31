package com.worktracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Row
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.domain.DayCell
import com.worktracker.domain.DayStatus
import com.worktracker.domain.LeaveEngine
import com.worktracker.domain.SummaryEngine
import com.worktracker.util.Dates
import com.worktracker.util.Format

@Composable
fun HomeScreen(vm: AppViewModel, onEdit: (Long) -> Unit) {
    val records by vm.records.collectAsStateWithLifecycle()
    val settings by vm.paySettings.collectAsStateWithLifecycle()
    val config by vm.taxConfig.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()

    val today = Dates.today()
    val week = remember(today) { Dates.weekOf(today) }
    val byDay = remember(records) { records.associateBy { it.epochDay } }
    val cells = remember(records, schedule) { SummaryEngine.buildCells(week.days(), byDay, schedule) }
    val summary = remember(records, schedule, settings, config) {
        SummaryEngine.weekSummary(week, records, schedule, settings, config)
    }
    val leave = remember(records, settings, today) {
        LeaveEngine.summarise(records, settings, today)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EstimateBanner(config.taxYearLabel)
        SummaryCard(
            title = "This week",
            subtitle = "${Format.shortDay(week.startEpochDay)} → ${Format.shortDay(week.endEpochDayExclusive - 1)}",
            s = summary
        )
        LeaveCard(leave)
        Text("Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        val pendingDays = cells.filter { it.status == DayStatus.WORKED_PENDING && it.expectedHours > 0.0 }
        if (pendingDays.size > 1) {
            FilledTonalButton(
                onClick = {
                    pendingDays.forEach {
                        vm.upsert(DayRecord(it.epochDay, RecordType.WORKED.name, it.expectedHours, confirmed = true))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Confirm all ${pendingDays.size} scheduled days") }
        }

        cells.forEach { cell ->
            DayRow(
                cell = cell,
                isToday = cell.epochDay == today,
                rate = SummaryEngine.rateFor(cell.record, settings),
                onClick = { onEdit(cell.epochDay) },
                onConfirm = {
                    vm.upsert(
                        DayRecord(
                            epochDay = cell.epochDay,
                            type = RecordType.WORKED.name,
                            hours = cell.expectedHours,
                            confirmed = true
                        )
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayRow(
    cell: DayCell,
    isToday: Boolean,
    rate: Double,
    onClick: () -> Unit,
    onConfirm: () -> Unit
) {
    val (statusText, statusColor) = when (cell.status) {
        DayStatus.WORKED_CONFIRMED -> "Worked ${Format.hours(cell.hours)}" to MaterialTheme.colorScheme.primary
        DayStatus.WORKED_PENDING -> "Expected ${Format.hours(cell.expectedHours)} · to confirm" to MaterialTheme.colorScheme.secondary
        DayStatus.ANNUAL_LEAVE -> "Annual leave (${Format.hours(cell.hours)})" to MaterialTheme.colorScheme.tertiary
        DayStatus.SICK -> "Sick" to MaterialTheme.colorScheme.tertiary
        DayStatus.BANK_HOLIDAY -> "Bank holiday (${Format.hours(cell.hours)})" to MaterialTheme.colorScheme.tertiary
        DayStatus.REST -> "Rest day" to MaterialTheme.colorScheme.outline
    }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    Format.shortDay(cell.epochDay) + if (isToday) "  · Today" else "",
                    fontWeight = FontWeight.Bold
                )
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)
                if (cell.record?.note?.isNotBlank() == true) {
                    Text(cell.record.note, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline)
                }
            }
            if (cell.status == DayStatus.WORKED_PENDING && cell.expectedHours > 0.0) {
                FilledTonalButton(onClick = onConfirm) { Text("Confirm") }
            } else if (cell.status == DayStatus.WORKED_CONFIRMED) {
                Text(Format.money(cell.hours * rate), fontWeight = FontWeight.Bold)
            }
        }
    }
}
