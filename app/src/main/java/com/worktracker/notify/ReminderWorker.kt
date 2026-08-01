package com.worktracker.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.worktracker.data.RecordType
import com.worktracker.data.Repository
import com.worktracker.domain.LeaveEngine
import com.worktracker.domain.SummaryEngine
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.LocalDate

/**
 * Runs once a day and posts whichever local reminders are due, based on the user's settings
 * and current data. Entirely on-device.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = Repository.get(applicationContext)
        val rem = repo.settings.reminders.value
        if (!rem.anyEnabled) return Result.success()

        // Reminders operate on the currently-selected job.
        val job = repo.currentJob() ?: return Result.success()
        val settings = job.paySettings()
        val config = repo.settings.taxConfigSet.value.forToday()
        val schedule = job.schedule()
        val records = repo.allRecordsOnce().filter { it.jobId == job.id }

        val today = Dates.today()
        val mondayIndex = Dates.mondayIndex(today)

        val started = settings.workStartEpochDay == 0L || today >= settings.workStartEpochDay
        // Daily: nudge to confirm today's hours if it's a working day and not yet confirmed.
        if (rem.dailyConfirm && started && schedule.expectedFor(mondayIndex) > 0.0) {
            val todayRec = records.firstOrNull { it.epochDay == today }
            val needsConfirm = todayRec == null ||
                (todayRec.recordType == RecordType.WORKED && !todayRec.confirmed)
            if (needsConfirm) {
                NotificationHelper.notify(
                    applicationContext, 1001, "Confirm today's hours",
                    "You're scheduled for ${Format.hours(schedule.expectedFor(mondayIndex))} today. Tap to confirm."
                )
            }
        }

        // Weekly: on the chosen weekday, nudge about hours still to confirm this week.
        if (rem.weeklyConfirm && mondayIndex == rem.weeklyDayIndex) {
            val week = Dates.weekOf(today)
            val summary = SummaryEngine.weekSummary(week, records, schedule, settings, config)
            if (summary.pendingHours > 0.0) {
                NotificationHelper.notify(
                    applicationContext, 1002, "Confirm this week's hours",
                    "${Format.hours(summary.pendingHours)} still to confirm for this week."
                )
            }
        }

        // Leave balance: on the 1st of the month.
        if (rem.leaveReminder && LocalDate.ofEpochDay(today).dayOfMonth == 1) {
            val leave = LeaveEngine.summarise(records, settings, today)
            NotificationHelper.notify(
                applicationContext, 1003, "Annual leave",
                "You have ${Format.days(leave.remainingDays)} of leave remaining this year."
            )
        }

        return Result.success()
    }
}
