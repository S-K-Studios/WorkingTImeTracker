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
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.domain.DayStatus
import com.worktracker.domain.LeaveEngine
import com.worktracker.domain.SummaryEngine
import com.worktracker.domain.payslipConfig
import com.worktracker.util.Dates
import com.worktracker.util.Format

@Composable
fun HomeScreen(vm: AppViewModel, onEdit: (Long) -> Unit, onOpenPaySettings: () -> Unit = {}) {
    val showUndo = com.worktracker.LocalSnackbar.current
    val haptics = rememberHaptics()
    val jobs by vm.jobs.collectAsStateWithLifecycle()
    val currentJobId by vm.currentJobId.collectAsStateWithLifecycle()
    val allRecords by vm.allRecords.collectAsStateWithLifecycle()
    val settings by vm.currentSettings.collectAsStateWithLifecycle()
    val configSet by vm.taxConfigSet.collectAsStateWithLifecycle()
    val rota by vm.currentRota.collectAsStateWithLifecycle()

    var combined by rememberSaveable { mutableStateOf(false) }
    val today = Dates.today()
    val week = remember(today) { Dates.weekOf(today) }
    val config = configSet.forEpochDay(week.startEpochDay)
    val range = "${Format.shortDay(week.startEpochDay)} – ${Format.shortDay(week.endEpochDayExclusive - 1)}"

    IosScreen(title = "This Week") {
        // Always show which job is active (the switcher chips only appear with 2+ jobs).
        val activeJob = jobs.firstOrNull { it.id == currentJobId }
        if (jobs.size <= 1 && activeJob != null) {
            androidx.compose.foundation.layout.Row(
                Modifier.padding(horizontal = 20.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.Text(
                    activeJob.displayName,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = com.worktracker.ui.theme.LocalIos.current.secondaryLabel,
                    modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                OfflineBadge()
            }
            Spacer(Modifier.height(8.dp))
        }
        if (jobs.size > 1) {
            JobSwitcher(jobs, currentJobId, combined, onJob = { vm.setCurrentJob(it); combined = false }, onAll = { combined = true })
            Spacer(Modifier.height(4.dp))
        }

        if (combined) {
            val summary = remember(allRecords, jobs, config, configSet) { SummaryEngine.combinedWeek(week, allRecords, jobs, config, configSet) }
            PeriodSummaryCard(header = "All jobs · $range", s = summary)
            SummarySection(header = "Breakdown", footer = "Combined across ${jobs.size} jobs. Estimates only.", s = summary)
            val ytd = remember(allRecords, jobs, configSet) { SummaryEngine.taxYearToDateCombined(today, allRecords, jobs, configSet) }
            TaxYearCard(ytd, configSet.forEpochDay(today).taxYearLabel)
            return@IosScreen
        }

        val records = remember(allRecords, currentJobId) { allRecords.filter { it.jobId == currentJobId } }
        val byDay = remember(records) { records.associateBy { it.epochDay } }
        val cells = remember(records, rota, settings) {
            SummaryEngine.buildCells(week.days(), byDay, rota, settings.workStartEpochDay)
        }
        val summary = remember(records, rota, settings, config, configSet) {
            SummaryEngine.weekSummary(week, records, rota, settings, config, configSet)
        }
        val leave = remember(records, settings, today) { LeaveEngine.summarise(records, settings, today) }
        val pendingDays = cells.filter { it.status == DayStatus.WORKED_PENDING && it.expectedHours > 0.0 }

        // Where today sits in the payslip cycle (cut-off countdown, cut-off date, payday).
        val countdown = remember(today, settings) {
            try { com.worktracker.domain.PayslipCountdown.of(today, settings.payslipConfig()) } catch (_: Throwable) { null }
        }
        if (countdown != null) {
            PayslipCutOffPill(countdown, onClick = onOpenPaySettings)
            Spacer(Modifier.height(10.dp))
        }

        val todayCell = cells.firstOrNull { it.epochDay == today }
        if (todayCell != null) {
            TodayHeroCard(
                cell = todayCell,
                rate = SummaryEngine.rateFor(todayCell.record, settings),
                netRatio = if (settings.showTakeHome && summary.gross > 0.0) summary.takeHome / summary.gross else null,
                onPrimary = {
                    val logged = com.worktracker.domain.QuickLog.patternRecord(currentJobId, todayCell)
                    if (logged != null) {
                        haptics.confirm()
                        vm.upsert(logged)
                        showUndo("Logged today's pattern · ${Format.hours(logged.hours)}") { vm.clearDay(today) }
                    }
                },
                onEdit = { onEdit(today) },
                onOvertime = if (com.worktracker.domain.QuickLog.overtimeAvailable(todayCell)) { minutes ->
                    val previous = todayCell.record
                    val updated = com.worktracker.domain.QuickLog.overtimeRecord(currentJobId, todayCell, minutes)
                    if (updated != null) {
                        haptics.confirm()
                        vm.upsert(updated)
                        val label = if (minutes % 60 == 0) "+${minutes / 60}h" else "+${minutes}m"
                        showUndo("Added $label overtime · ${Format.hours(updated.hours)} today") {
                            if (previous == null) vm.clearDay(today) else vm.upsert(previous)
                        }
                    }
                } else null
            )
            Spacer(Modifier.height(6.dp))
        }
        if (records.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            EmptyStateCard(
                title = "No shifts logged yet",
                body = if (todayCell?.status == DayStatus.WORKED_PENDING)
                    "Your schedule is pre-filled. Tap Log Today's Pattern above and your payslip estimate starts building."
                else "Nothing is scheduled today. Add a shift and your payslip estimate starts building.",
                actionLabel = if (todayCell?.status == DayStatus.WORKED_PENDING) null else "Add a shift",
                onAction = if (todayCell?.status == DayStatus.WORKED_PENDING) null else ({ onEdit(today) })
            )
            Spacer(Modifier.height(6.dp))
        }
        PeriodSummaryCard(
            header = range, s = summary, showTakeHome = settings.showTakeHome,
            onToggleTakeHome = { vm.updateCurrentJobSettings(settings.copy(showTakeHome = !settings.showTakeHome)) }
        )
        SummarySection(
            header = "Breakdown",
            footer = if (settings.showTakeHome) "Tax, NI, holiday & sick pay are estimates (${config.taxYearLabel} rates), not a payslip." else "Gross pay including allowances. Take-home estimate is switched off.",
            s = summary, showTakeHome = settings.showTakeHome
        )
        val ytd = remember(records, rota, settings, configSet) {
            SummaryEngine.taxYearToDate(today, records, rota, settings, configSet)
        }
        TaxYearCard(ytd, configSet.forEpochDay(today).taxYearLabel, showTakeHome = settings.showTakeHome)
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
                            haptics.confirm()
                            vm.upsert(DayRecord(currentJobId, cell.epochDay, RecordType.WORKED.name, cell.expectedHours, confirmed = true))
                        },
                        bankHoliday = com.worktracker.domain.BankHolidays.nameOf(cell.epochDay, settings.bankHolidayRegion)
                    )
                }
            }
        )
    }
}
