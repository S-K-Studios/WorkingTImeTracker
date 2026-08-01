package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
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
    val cells = remember(records, schedule, settings) {
        SummaryEngine.buildCells(week.days(), byDay, schedule, settings.workStartEpochDay)
    }
    val summary = remember(records, schedule, settings, config) {
        SummaryEngine.weekSummary(week, records, schedule, settings, config)
    }
    val leave = remember(records, settings, today) { LeaveEngine.summarise(records, settings, today) }
    val pendingDays = cells.filter { it.status == DayStatus.WORKED_PENDING && it.expectedHours > 0.0 }

    IosScreen(title = "This Week") {
        SummarySection(
            header = "${Format.shortDay(week.startEpochDay)} – ${Format.shortDay(week.endEpochDayExclusive - 1)}",
            footer = "Tax, NI, holiday & sick pay are estimates (${config.taxYearLabel} rates), not a payslip.",
            s = summary
        )

        LeaveSection(leave)

        if (pendingDays.size > 1) {
            Spacer(Modifier.height(14.dp))
            ContentPadding {
                PrimaryButton("Confirm all ${pendingDays.size} scheduled days", onClick = {
                    pendingDays.forEach {
                        vm.upsert(DayRecord(it.epochDay, RecordType.WORKED.name, it.expectedHours, confirmed = true))
                    }
                })
            }
        }

        InsetGroup(
            header = "Days",
            rows = cells.map { cell ->
                {
                    DayRowContent(
                        cell = cell,
                        isToday = cell.epochDay == today,
                        rate = SummaryEngine.rateFor(cell.record, settings),
                        onClick = { onEdit(cell.epochDay) },
                        onConfirm = {
                            vm.upsert(DayRecord(cell.epochDay, RecordType.WORKED.name, cell.expectedHours, confirmed = true))
                        }
                    )
                }
            }
        )
    }
}
