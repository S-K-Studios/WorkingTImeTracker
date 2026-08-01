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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.domain.DayStatus
import com.worktracker.domain.SummaryEngine
import com.worktracker.ui.theme.LocalIos
import com.worktracker.util.CsvExport
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import com.worktracker.util.Format

@Composable
fun HistoryScreen(vm: AppViewModel, onEdit: (Long) -> Unit) {
    val ios = LocalIos.current
    val context = LocalContext.current
    val records by vm.records.collectAsStateWithLifecycle()
    val settings by vm.paySettings.collectAsStateWithLifecycle()
    val config by vm.taxConfig.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()

    // rememberSaveable so the viewed period survives navigating to a day and back
    // (editing a past day keeps you on that week/month instead of snapping to today).
    var monthly by rememberSaveable { mutableStateOf(false) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val today = Dates.today()

    val range: DayRange = remember(monthly, offset) {
        if (monthly) Dates.monthOffset(today, offset) else Dates.weekOffset(today, offset)
    }
    val summary = remember(records, schedule, settings, config, monthly, offset) {
        if (monthly) SummaryEngine.monthSummary(range, records, schedule, settings, config)
        else SummaryEngine.weekSummary(range, records, schedule, settings, config)
    }
    val byDay = remember(records) { records.associateBy { it.epochDay } }
    val periodLabel = if (monthly) Format.month(range.startEpochDay)
    else "${Format.shortDay(range.startEpochDay)} – ${Format.shortDay(range.endEpochDayExclusive - 1)}"

    val cells = if (monthly)
        SummaryEngine.buildCells(range.days(), byDay, schedule, settings.workStartEpochDay)
            .filter { it.status != DayStatus.REST && it.status != DayStatus.WORKED_PENDING }
    else
        SummaryEngine.buildCells(range.days(), byDay, schedule, settings.workStartEpochDay)

    IosScreen(title = "History") {
        ContentPadding {
            SegmentedControl(listOf("Weekly", "Monthly"), if (monthly) 1 else 0) {
                monthly = it == 1; offset = 0
            }
        }
        Spacer(Modifier.height(8.dp))

        // Period navigator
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

        SummarySection(header = "Summary", footer = null, s = summary)

        InsetGroup(rows = listOf {
            NavRow("Export all to CSV", titleColor = ios.blue, showChevron = false, onClick = {
                val uri = CsvExport.writeCsv(context, records, schedule, settings, config)
                context.startActivity(Intent.createChooser(CsvExport.shareIntent(uri), "Export CSV"))
            })
        })

        if (cells.isEmpty()) {
            SectionFooter("Nothing recorded in this period.")
        } else {
            InsetGroup(
                header = "Days",
                rows = cells.map { cell ->
                    {
                        DayRowContent(
                            cell = cell,
                            isToday = cell.epochDay == today,
                            rate = SummaryEngine.rateFor(cell.record, settings),
                            onClick = { onEdit(cell.epochDay) },
                            onConfirm = null
                        )
                    }
                }
            )
        }
    }
}
