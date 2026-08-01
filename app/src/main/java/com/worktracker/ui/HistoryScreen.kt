package com.worktracker.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.domain.DayStatus
import com.worktracker.domain.SummaryEngine
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.DataExport
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import com.worktracker.util.Format

@Composable
fun HistoryScreen(vm: AppViewModel, onEdit: (Long) -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val allRecords by vm.allRecords.collectAsStateWithLifecycle()
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val schedule by vm.currentSchedule.collectAsStateWithLifecycle()

    var monthly by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var combined by rememberSaveable { mutableStateOf(false) }
    val today = Dates.today()

    val range: DayRange = remember(monthly, offset) {
        if (monthly) Dates.monthOffset(today, offset) else Dates.weekOffset(today, offset)
    }
    val config = configSet.forEpochDay(range.startEpochDay)
    val periodLabel = if (monthly) Format.month(range.startEpochDay)
    else "${Format.shortDay(range.startEpochDay)} – ${Format.shortDay(range.endEpochDayExclusive - 1)}"

    val records = allRecords.filter { it.jobId == currentJobId }
    val byDay = records.associateBy { it.epochDay }

    IosScreen(title = "History") {
        if (jobs.size > 1) {
            JobSwitcher(jobs, currentJobId, combined, onJob = { vm.setCurrentJob(it); combined = false }, onAll = { combined = true })
            Spacer(Modifier.height(8.dp))
        }

        ContentPadding {
            SegmentedControl(listOf("Weekly", "Monthly"), if (monthly) 1 else 0) { monthly = it == 1; offset = 0 }
        }
        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = ios.blue,
                modifier = Modifier.clickable { offset-- }.padding(8.dp))
            Text(periodLabel, style = MaterialTheme.typography.titleMedium, color = ios.label,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next",
                tint = if (offset < 0) ios.blue else ios.tertiaryLabel,
                modifier = Modifier.clickable(enabled = offset < 0) { offset++ }.padding(8.dp))
            if (offset != 0) {
                Text("Today", style = MaterialTheme.typography.bodyLarge, color = ios.blue,
                    modifier = Modifier.clickable { offset = 0 }.padding(start = 4.dp, top = 6.dp, bottom = 6.dp, end = 4.dp))
            }
        }

        if (combined) {
            val summary = remember(allRecords, jobs, config, monthly, offset) {
                if (monthly) SummaryEngine.combinedMonth(range, allRecords, jobs, config)
                else SummaryEngine.combinedWeek(range, allRecords, jobs, config)
            }
            SummarySection(header = "All jobs", footer = "Combined across ${jobs.size} jobs.", s = summary)
            return@IosScreen
        }

        val summary = remember(records, schedule, settings, config, monthly, offset) {
            if (monthly) SummaryEngine.monthSummary(range, records, schedule, settings, config)
            else SummaryEngine.weekSummary(range, records, schedule, settings, config)
        }
        val cells = SummaryEngine.buildCells(range.days(), byDay, schedule, settings.workStartEpochDay)

        // Day view first (calendar for a month, a 7-day list for a week)…
        if (monthly) {
            Spacer(Modifier.height(4.dp))
            CalendarGrid(cells, today, onEdit)
            CalendarLegend()
        } else {
            InsetGroup(
                header = "Days",
                rows = cells.map { cell ->
                    { DayRowContent(cell, cell.epochDay == today, SummaryEngine.rateFor(cell.record, settings), { onEdit(cell.epochDay) }, null) }
                }
            )
        }

        // …then the financial overview below.
        SummarySection(header = "Financial overview", footer = null, s = summary)

        InsetGroup(
            footer = "Exports every job's records. Both CSV and Excel (.xlsx) open in Excel or Google Sheets.",
            rows = listOf(
                {
                    NavRow("Export all jobs (CSV)", titleColor = ios.blue, showChevron = false, onClick = {
                        val uri = DataExport.writeCsv(context, DataExport.buildRows(jobs, allRecords))
                        context.startActivity(Intent.createChooser(DataExport.shareIntent(uri, "text/csv"), "Export CSV"))
                    })
                },
                {
                    NavRow("Export all jobs (Excel)", titleColor = ios.blue, showChevron = false, onClick = {
                        val uri = DataExport.writeXlsx(context, DataExport.buildRows(jobs, allRecords))
                        context.startActivity(Intent.createChooser(
                            DataExport.shareIntent(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), "Export Excel"))
                    })
                }
            )
        )
    }
}
