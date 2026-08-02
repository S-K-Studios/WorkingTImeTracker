package com.worktracker.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.RecordType
import com.worktracker.data.Repository
import com.worktracker.domain.LeaveEngine
import com.worktracker.domain.SummaryEngine
import com.worktracker.pay.TaxYearConfig
import com.worktracker.util.Dates
import com.worktracker.util.Format
import java.time.LocalDate

/**
 * Runs once a day and posts whichever local reminders are due, based on the user's settings
 * and current data. Entirely on-device. Reminders apply across every job — each job gets its
 * own notification (tagged by job id) so multi-job users aren't only nudged about one of them.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = Repository.get(applicationContext)
        val rem = repo.settings.reminders.value
        if (!rem.anyEnabled) return Result.success()

        val jobs = repo.allJobsOnce()
        if (jobs.isEmpty()) return Result.success()
        val config = repo.settings.taxConfigSet.value.forToday()
        val allRecords = repo.allRecordsOnce()

        val today = Dates.today()
        val mondayIndex = Dates.mondayIndex(today)
        val tagWithJobName = jobs.size > 1

        for (job in jobs) {
            remindForJob(
                job, allRecords.filter { it.jobId == job.id }, rem, config,
                today, mondayIndex, tagWithJobName
            )
        }

        return Result.success()
    }

    private fun remindForJob(
        job: Job,
        records: List<DayRecord>,
        rem: ReminderSettings,
        config: TaxYearConfig,
        today: Long,
        mondayIndex: Int,
        tagWithJobName: Boolean
    ) {
        val settings = job.paySettings()
        val rota = job.rota()
        val expectedToday = rota.expectedFor(today)
        val jobTag = if (tagWithJobName) " · ${job.name}" else ""
        // Spread each job's three notification ids into its own block so jobs don't clobber
        // each other's notifications.
        val base = 1000 + (job.id.toInt() * 10)

        val started = settings.workStartEpochDay == 0L || today >= settings.workStartEpochDay
        // Daily: nudge to confirm today's hours if it's a working day and not yet confirmed.
        if (rem.dailyConfirm && started && expectedToday > 0.0) {
            val todayRec = records.firstOrNull { it.epochDay == today }
            val needsConfirm = todayRec == null ||
                (todayRec.recordType == RecordType.WORKED && !todayRec.confirmed)
            if (needsConfirm) {
                NotificationHelper.notify(
                    applicationContext, base + 1, "Confirm today's hours$jobTag",
                    "You're scheduled for ${Format.hours(expectedToday)} today. Tap to confirm."
                )
            }
        }

        // Weekly: on the chosen weekday, nudge about hours still to confirm this week.
        if (rem.weeklyConfirm && mondayIndex == rem.weeklyDayIndex) {
            val week = Dates.weekOf(today)
            val summary = SummaryEngine.weekSummary(week, records, rota, settings, config)
            if (summary.pendingHours > 0.0) {
                NotificationHelper.notify(
                    applicationContext, base + 2, "Confirm this week's hours$jobTag",
                    "${Format.hours(summary.pendingHours)} still to confirm for this week."
                )
            }
        }

        // Leave balance: on the 1st of the month.
        if (rem.leaveReminder && LocalDate.ofEpochDay(today).dayOfMonth == 1) {
            val leave = LeaveEngine.summarise(records, settings, today)
            NotificationHelper.notify(
                applicationContext, base + 3, "Annual leave$jobTag",
                "You have ${Format.days(leave.remainingDays)} of leave remaining this year."
            )
        }
    }
}
