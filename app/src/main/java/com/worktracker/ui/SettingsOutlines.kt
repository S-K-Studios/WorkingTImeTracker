package com.worktracker.ui

import com.worktracker.data.Job
import com.worktracker.domain.payslipConfig
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.StudentLoanPlan
import com.worktracker.pay.TaxConfigSet
import com.worktracker.util.Format
import java.util.Locale

/**
 * One concise outline per Settings option: what it does and/or its current value, so no row is a
 * bare title. Pure functions (no Android types) so they are unit-tested.
 */
object SettingsOutlines {

    fun jobs(jobs: List<Job>, current: Job?): String {
        val n = jobs.size
        val active = current?.displayName ?: "none"
        return "${if (n == 1) "1 job" else "$n jobs"} · active: $active"
    }

    fun jobRow(job: Job): String {
        val s = job.paySettings()
        val weeks = job.rotationWeeks.coerceIn(1, 4)
        return "${Format.money(s.hourlyRate)}/hr · ${s.payslipFrequency.label.lowercase(Locale.UK)} pay · " +
            "${if (weeks == 1) "1-week" else "$weeks-week"} pattern"
    }

    const val ADD_JOB = "New profile with its own title, company, shifts, rate and payslips"
    fun editJob(current: Job?) = "Change the title and company shown for ${current?.displayName ?: "this job"}"
    const val FILL_HOLIDAYS = "Adds this tax year's bank holidays to the active job on your working days"
    const val CLEAR_RECORDS = "Deletes the active job's recorded days; keeps the job and its settings"
    const val DELETE_JOB = "Removes the active job and all of its records"

    fun startDate(start: Long): String =
        if (start > 0L) "From ${Format.day(start)} — earlier days are left empty"
        else "Not set — the schedule pre-fills every past day"

    fun schedule(job: Job?): String {
        if (job == null) return "No active job"
        val weeks = job.rotationWeeks.coerceIn(1, 4)
        val hours = (1..weeks).map { job.scheduleWeek(it).weeklyTotal }
        val total = hours.average().let { if (it.isNaN()) 0.0 else it }
        return "${if (weeks == 1) "1-week pattern" else "$weeks-week rota"} · ${Format.hours(total)} per week" +
            if (weeks > 1) " on average" else ""
    }

    fun pay(s: PaySettings): String {
        val pension = if (s.pensionScheme == PensionScheme.NONE) "no pension" else "pension ${Format.plain(s.pensionPercent)}%"
        val loan = if (s.studentLoanPlan == StudentLoanPlan.NONE && !s.hasPostgradLoan) "" else " · student loan"
        return "${Format.money(s.hourlyRate)}/hr · tax code ${s.taxCode} · $pension$loan"
    }

    fun payslip(s: PaySettings): String = s.payslipConfig().summary()

    fun allowances(s: PaySettings): String = allowanceSummary(s.allowances).let {
        if (it == "None") "Off — add Sunday, night or custom allowances" else it
    }

    fun leave(s: PaySettings): String =
        "${Format.days(s.leaveEntitlementDays)} a year · leave year starts ${s.leaveYearStartDay}/${s.leaveYearStartMonth}"

    fun reminders(r: ReminderSettings): String {
        val on = buildList {
            if (r.dailyConfirm) add("daily")
            if (r.weeklyConfirm) add("weekly")
            if (r.leaveReminder) add("leave")
        }
        return if (on.isEmpty()) "Off — no reminders will be sent" else "On: ${on.joinToString(", ")} · at ${r.reminderHour}:00"
    }

    fun security(lockEnabled: Boolean) =
        if (lockEnabled) "App lock on — unlock needed each time you open the app" else "App lock off"

    fun taxRates(set: TaxConfigSet) =
        "${set.forToday().taxYearLabel} rates in use · ${set.configs.size} tax years, all editable"

    const val BACKUP = "Export all jobs, shifts and settings to a file, or restore one"
    const val BACKUP_EXPORT = "Saves everything to a JSON file you choose"
    const val BACKUP_RESTORE = "Replaces the current data with a backup file"
    const val BACKUP_ENCRYPT = "Password-protects the exported file"

    fun diagnostics(entries: Int, kb: Long) =
        "$entries logged ${if (entries == 1) "entry" else "entries"} · $kb KB · stored only on this device"

    const val DIAG_VIEW = "Read the on-device crash and error log"
    const val DIAG_COPY = "Copies the full report to the clipboard"
    const val DIAG_EXPORT = "Shares the log file through the system share sheet"
    const val DIAG_CLEAR = "Deletes every stored log entry"
    const val DELETE_ALL = "Erases every job, shift, allowance and setting, then restarts setup"

    // Toggle / option outlines
    const val REM_DAILY = "A nudge each working day until today's hours are confirmed"
    const val REM_WEEKLY = "A weekly nudge about unconfirmed hours, on the day you pick"
    const val REM_LEAVE = "On the 1st of the month: how much annual leave is left"
    const val APP_LOCK = "Uses your device's fingerprint, face or PIN"
    const val POSTGRAD = "Adds 6% above the Postgraduate Loan threshold"
    const val TEST_NOTIFICATION = "Sends one reminder right now to check notifications work"
}

fun SettingsOutlines.pensionScheme(s: PensionScheme): String = when (s) {
    PensionScheme.NET_PAY_ARRANGEMENT -> "Taken before Income Tax, not before NI"
    PensionScheme.RELIEF_AT_SOURCE -> "Taken after tax; provider adds basic-rate relief"
    PensionScheme.SALARY_SACRIFICE -> "Reduces pay before both tax and NI"
    PensionScheme.NONE -> "No workplace pension deducted"
}
