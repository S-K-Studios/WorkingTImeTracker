package com.worktracker.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.domain.DayCell
import com.worktracker.domain.DayStatus
import com.worktracker.domain.SummaryEngine
import com.worktracker.util.CsvExport
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import com.worktracker.util.Format

@Composable
fun HistoryScreen(vm: AppViewModel, onEdit: (Long) -> Unit) {
    val context = LocalContext.current
    val records by vm.records.collectAsStateWithLifecycle()
    val settings by vm.paySettings.collectAsStateWithLifecycle()
    val config by vm.taxConfig.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()

    var monthly by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    val today = Dates.today()

    val range: DayRange = remember(monthly, offset) {
        if (monthly) Dates.monthOffset(today, offset) else Dates.weekOffset(today, offset)
    }
    val summary = remember(records, schedule, settings, config, monthly, offset) {
        if (monthly) SummaryEngine.monthSummary(range, records, schedule, settings, config)
        else SummaryEngine.weekSummary(range, records, schedule, settings, config)
    }
    val byDay = remember(records) { records.associateBy { it.epochDay } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!monthly, { monthly = false; offset = 0 }, { Text("Weekly") })
            FilterChip(monthly, { monthly = true; offset = 0 }, { Text("Monthly") })
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { offset-- }) { Icon(Icons.Filled.ChevronLeft, "Previous") }
            Text(
                if (monthly) Format.month(range.startEpochDay)
                else "${Format.shortDay(range.startEpochDay)} → ${Format.shortDay(range.endEpochDayExclusive - 1)}",
                style = MaterialTheme.typography.titleSmall
            )
            IconButton(onClick = { offset++ }, enabled = offset < 0) { Icon(Icons.Filled.ChevronRight, "Next") }
        }

        SummaryCard(if (monthly) "Month" else "Week", "", summary)

        OutlinedButton(
            onClick = {
                val uri = CsvExport.writeCsv(context, records, schedule, settings, config)
                context.startActivity(Intent.createChooser(CsvExport.shareIntent(uri), "Export CSV"))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Share, contentDescription = null)
            Text("  Export all to CSV")
        }

        Text("Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        val cells = if (monthly)
            SummaryEngine.buildCells(range.days(), byDay, schedule)
                .filter { it.status != DayStatus.REST && it.status != DayStatus.WORKED_PENDING }
        else
            SummaryEngine.buildCells(range.days(), byDay, schedule)

        if (cells.isEmpty()) {
            Text("Nothing recorded in this period.", color = MaterialTheme.colorScheme.outline)
        } else {
            cells.forEach { cell -> HistoryDayRow(cell, SummaryEngine.rateFor(cell.record, settings)) { onEdit(cell.epochDay) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDayRow(cell: DayCell, rate: Double, onClick: () -> Unit) {
    val label = when (cell.status) {
        DayStatus.WORKED_CONFIRMED -> "Worked ${Format.hours(cell.hours)}"
        DayStatus.WORKED_PENDING -> "Expected ${Format.hours(cell.expectedHours)} · to confirm"
        DayStatus.ANNUAL_LEAVE -> "Annual leave (${Format.hours(cell.hours)})"
        DayStatus.SICK -> "Sick"
        DayStatus.BANK_HOLIDAY -> "Bank holiday (${Format.hours(cell.hours)})"
        DayStatus.REST -> "Rest day"
    }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier) {
                Text(Format.shortDay(cell.epochDay), fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
            if (cell.status == DayStatus.WORKED_CONFIRMED)
                Text(Format.money(cell.hours * rate), fontWeight = FontWeight.Bold)
        }
    }
}
