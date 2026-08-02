package com.worktracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val allRecords by vm.allRecords.collectAsStateWithLifecycle()
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val schedule by vm.currentSchedule.collectAsStateWithLifecycle()

    var combined by rememberSaveable { mutableStateOf(false) }
    val today = Dates.today()
    val week = remember(today) { Dates.weekOf(today) }
    val config = configSet.forEpochDay(week.startEpochDay)
    val range = "${Format.shortDay(week.startEpochDay)} – ${Format.shortDay(week.endEpochDayExclusive - 1)}"

    IosScreen(title = "This Week") {
        if (jobs.size > 1) {
            JobSwitcher(jobs, currentJobId, combined, onJob = { vm.setCurrentJob(it); combined = false }, onAll = { combined = true })
            Spacer(Modifier.height(4.dp))
        }

        if (combined) {
            val summary = remember(allRecords, jobs, config) { SummaryEngine.combinedWeek(week, allRecords, jobs, config) }
            SummarySection(header = "All jobs · $range", footer = "Combined across ${jobs.size} jobs. Estimates only.", s = summary)
            val ytd = remember(allRecords, jobs, configSet) { SummaryEngine.taxYearToDateCombined(today, allRecords, jobs, configSet) }
            TaxYearCard(ytd, configSet.forEpochDay(today).taxYearLabel)
            return@IosScreen
        }

        val records = remember(allRecords, currentJobId) { allRecords.filter { it.jobId == currentJobId } }
        val byDay = remember(records) { records.associateBy { it.epochDay } }
        val cells = remember(records, schedule, settings) {
            SummaryEngine.buildCells(week.days(), byDay, schedule, settings.workStartEpochDay)
        }
        val summary = remember(records, schedule, settings, config) {
            SummaryEngine.weekSummary(week, records, schedule, settings, config)
        }
        val leave = remember(records, settings, today) { LeaveEngine.summarise(records, settings, today) }
        val pendingDays = cells.filter { it.status == DayStatus.WORKED_PENDING && it.expectedHours > 0.0 }

        SummarySection(header = range, footer = "Tax, NI, holiday & sick pay are estimates (${config.taxYearLabel} rates), not a payslip.", s = summary)
        val ytd = remember(records, schedule, settings, configSet) {
            SummaryEngine.taxYearToDate(today, records, schedule, settings, configSet)
        }
        TaxYearCard(ytd, configSet.forEpochDay(today).taxYearLabel)
        LeaveSection(leave)

        if (pendingDays.size > 1) {
            Spacer(Modifier.height(14.dp))
            ContentPadding {
                PrimaryButton("Confirm all ${pendingDays.size} scheduled days", onClick = {
                    pendingDays.forEach {
                        vm.upsert(DayRecord(currentJobId, it.epochDay, RecordType.WORKED.name, it.expectedHours, confirmed = true))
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
                            vm.upsert(DayRecord(currentJobId, cell.epochDay, RecordType.WORKED.name, cell.expectedHours, confirmed = true))
                        }
                    )
                }
            }
        )
    }
}
