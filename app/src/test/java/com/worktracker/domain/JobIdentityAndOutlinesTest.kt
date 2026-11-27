package com.worktracker.domain

import com.worktracker.data.BackupManager
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.RecordType
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.AllowanceMode
import com.worktracker.pay.AllowanceRule
import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PaydayRule
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.WeeklySchedule
import com.worktracker.ui.SettingsOutlines
import com.worktracker.ui.pensionScheme
import com.worktracker.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JobIdentityAndOutlinesTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private val monday = d(2026, 11, 23)
    private val config = TaxConfigSet.DEFAULT.forEpochDay(monday)

    // ---- (b) job title & company, multi-job separation ----

    @Test
    fun titleAndCompanyAreStoredSeparatelyAndLabelIsCombined() {
        val j = Job(name = "Job 1").withIdentity("  Care Assistant ", " Sunrise Care Ltd ")
        assertEquals("Care Assistant", j.jobTitle)
        assertEquals("Sunrise Care Ltd", j.company)
        assertEquals("Care Assistant · Sunrise Care Ltd", j.displayName)
        assertEquals(j.displayName, j.name) // every screen that shows `name` gets the combined label
    }

    @Test
    fun blankIdentityFallsBackToTheExistingName() {
        assertEquals("Job 1", Job(name = "Job 1").withIdentity("", "").displayName)
        assertEquals("Cashier", Job(name = "Job 1").withIdentity("Cashier", "").displayName)
        assertEquals("Tesco", Job(name = "Job 1").withIdentity("", "Tesco").displayName)
    }

    @Test
    fun identitySurvivesSettingsSavesAndBackupRoundTrip() {
        val job = Job(id = 3, name = "x").withIdentity("Chef", "Bistro Ltd")
        // Saving pay settings rebuilds the job via Job.from(...).copy(identity) — mirror AppViewModel.
        val saved = Job.from(job.id, job.name, job.position, job.paySettings().copy(hourlyRate = 14.0), job.schedule())
            .copy(jobTitle = job.jobTitle, company = job.company)
        assertEquals("Chef · Bistro Ltd", saved.displayName)
        val back = BackupManager.import(BackupManager.export(
            BackupManager.Snapshot(listOf(saved), emptyList(), TaxConfigSet.DEFAULT, ReminderSettings())
        )).jobs.single()
        assertEquals("Chef", back.jobTitle); assertEquals("Bistro Ltd", back.company)
        assertEquals(14.0, back.hourlyRate, 1e-9)
    }

    @Test
    fun twoJobsKeepSeparateRatesAllowancesPayslipRulesAndRecords() {
        val a = Job(id = 1).withIdentity("Nurse", "NHS").copy(hourlyRate = 20.0, scheduleCsv = "8,8,8,8,8,0,0")
        val b = Job(id = 2).withIdentity("Barista", "Cafe Ltd").copy(
            hourlyRate = 11.0, scheduleCsv = "6,6,6,6,6,6,6",
            sundayEnabled = true, sundayMode = AllowanceMode.PER_SHIFT.name, sundayRate = 20.0,
            payslipFrequency = PayFrequency.MONTHLY.name, paydayValue = 25
        )
        val week = Dates.weekOf(monday)
        val recs = listOf(a, b).flatMap { j -> week.days().map { DayRecord(j.id, it, RecordType.WORKED.name, j.schedule().expectedFor(Dates.mondayIndex(it)), true) } }
        fun sum(j: Job) = SummaryEngine.weekSummary(week, recs.filter { it.jobId == j.id }, j.rota(), j.paySettings(), config)
        val sa = sum(a); val sb = sum(b)
        assertEquals(40.0, sa.workedHours, 1e-9); assertEquals(42.0, sb.workedHours, 1e-9)
        assertEquals(0.0, sa.allowances, 1e-9)
        assertEquals(20.0, sb.allowances, 1e-9)            // Sunday premium only on job B
        assertEquals(PayFrequency.WEEKLY, a.paySettings().payslipFrequency)
        assertEquals(PayFrequency.MONTHLY, b.paySettings().payslipFrequency)
        // Combined view adds the jobs without mixing their settings.
        val combined = SummaryEngine.combinedWeek(week, recs, listOf(a, b), config)
        assertEquals(sa.gross + sb.gross, combined.gross, 1e-6)
    }

    @Test
    fun payCycleSettingsPersistThroughJobAndBackup() {
        val s = PaySettings(
            payslipFrequency = PayFrequency.FORTNIGHTLY, paydayValue = 5, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY,
            cutOffDaysBefore = 14, cycleAnchorEpochDay = d(2026, 12, 4), paydayRule = PaydayRule.LAST_WORKING_DAY, weekendAdjust = false
        )
        val job = Job.from(1, "J", 0, s, WeeklySchedule())
        assertEquals(s.payslipConfig(), job.paySettings().payslipConfig())
        val back = BackupManager.import(BackupManager.export(
            BackupManager.Snapshot(listOf(job), emptyList(), TaxConfigSet.DEFAULT, ReminderSettings())
        )).jobs.single()
        assertEquals(s.payslipConfig(), back.paySettings().payslipConfig())
        assertEquals(14, back.cutOffDaysBefore); assertEquals(d(2026, 12, 4), back.cycleAnchorEpochDay)
        assertFalse(back.weekendAdjust)
    }

    // ---- (d) Settings outlines ----

    private val job = Job(id = 1).withIdentity("Care Assistant", "Sunrise Care").copy(
        hourlyRate = 12.5, rotationWeeks = 2, scheduleCsv = "8,8,8,8,8,0,0", scheduleCsv2 = "0,0,0,0,0,8,8",
        payslipFrequency = PayFrequency.FORTNIGHTLY.name, cutOffRule = CutOffRule.DAYS_BEFORE_PAYDAY.name, cutOffDaysBefore = 14,
        cycleAnchorEpochDay = d(2026, 12, 4), sundayEnabled = true, sundayMode = AllowanceMode.PERCENT.name, sundayRate = 25.0
    )

    @Test
    fun jobsOutlineShowsCountAndActiveJob() {
        assertEquals("2 jobs · active: Care Assistant · Sunrise Care", SettingsOutlines.jobs(listOf(job, Job(id = 2)), job))
        assertEquals("1 job · active: none", SettingsOutlines.jobs(listOf(job), null))
    }

    @Test
    fun jobRowOutlineShowsRatePayCycleAndPattern() {
        assertEquals("£12.50/hr · bi-weekly (fortnightly) pay · 2-week pattern", SettingsOutlines.jobRow(job))
    }

    @Test
    fun scheduleOutlineShowsPatternLengthAndAverageHours() {
        assertTrue(SettingsOutlines.schedule(job).startsWith("2-week rota · "))
        assertTrue(SettingsOutlines.schedule(job).endsWith("on average"))
        assertTrue(SettingsOutlines.schedule(Job()).startsWith("1-week pattern · "))
        assertEquals("No active job", SettingsOutlines.schedule(null))
    }

    @Test
    fun payslipOutlineShowsFrequencyAndCutOffOffset() {
        assertEquals("Bi-weekly (fortnightly) · paid Fridays · cut-off 2 weeks before payday", SettingsOutlines.payslip(job.paySettings()))
    }

    @Test
    fun allowanceOutlineShowsActiveAllowancesOrHowToAddThem() {
        assertEquals("Sunday 25%", SettingsOutlines.allowances(job.paySettings()))
        assertEquals("Off — add Sunday, night or custom allowances", SettingsOutlines.allowances(PaySettings()))
    }

    @Test
    fun otherOutlinesAreConciseAndNeverBlank() {
        val s = PaySettings()
        listOf(
            SettingsOutlines.pay(s), SettingsOutlines.leave(s), SettingsOutlines.startDate(0L), SettingsOutlines.startDate(d(2026, 1, 5)),
            SettingsOutlines.reminders(ReminderSettings()), SettingsOutlines.reminders(ReminderSettings(dailyConfirm = true, leaveReminder = true)),
            SettingsOutlines.security(false), SettingsOutlines.security(true), SettingsOutlines.taxRates(TaxConfigSet.DEFAULT),
            SettingsOutlines.diagnostics(0, 0), SettingsOutlines.diagnostics(3, 12), SettingsOutlines.editJob(job), SettingsOutlines.editJob(null),
            SettingsOutlines.ADD_JOB, SettingsOutlines.FILL_HOLIDAYS, SettingsOutlines.CLEAR_RECORDS, SettingsOutlines.DELETE_JOB,
            SettingsOutlines.BACKUP, SettingsOutlines.BACKUP_EXPORT, SettingsOutlines.BACKUP_RESTORE, SettingsOutlines.BACKUP_ENCRYPT,
            SettingsOutlines.DIAG_VIEW, SettingsOutlines.DIAG_COPY, SettingsOutlines.DIAG_EXPORT, SettingsOutlines.DIAG_CLEAR,
            SettingsOutlines.DELETE_ALL, SettingsOutlines.REM_DAILY, SettingsOutlines.REM_WEEKLY, SettingsOutlines.REM_LEAVE,
            SettingsOutlines.APP_LOCK, SettingsOutlines.POSTGRAD, SettingsOutlines.TEST_NOTIFICATION
        ).forEach { assertTrue("blank or too long outline: '$it'", it.isNotBlank() && it.length <= 100) }
        com.worktracker.pay.PensionScheme.entries.forEach { assertTrue(SettingsOutlines.pensionScheme(it).isNotBlank()) }
        assertEquals("Off — no reminders will be sent", SettingsOutlines.reminders(ReminderSettings()))
        assertEquals("On: daily, leave · at 18:00", SettingsOutlines.reminders(ReminderSettings(dailyConfirm = true, leaveReminder = true)))
        assertEquals("3 logged entries · 12 KB · stored only on this device", SettingsOutlines.diagnostics(3, 12))
    }
}
