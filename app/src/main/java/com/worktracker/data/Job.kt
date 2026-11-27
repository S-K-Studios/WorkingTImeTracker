package com.worktracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.worktracker.domain.Rota
import com.worktracker.pay.AgeBand
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.AllowanceMode
import com.worktracker.pay.AllowanceRule
import com.worktracker.pay.CutOffRule
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaydayRule
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionBasis
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.StudentLoanPlan
import com.worktracker.pay.TaxBasis
import com.worktracker.pay.UkNation
import com.worktracker.pay.WeeklySchedule

/**
 * A job. Each job carries its own pay settings and weekly schedule, and owns its own day records.
 * National figures (tax bands, NI, SSP) and reminders remain global, shared across all jobs.
 *
 * The schedule can repeat over 1–4 weeks (a "rota"): [scheduleCsv] is always week 1; weeks 2–4
 * are only used when [rotationWeeks] says the pattern is that long. [rotationAnchorEpochDay] is
 * any day inside week 1 of the pattern, used to work out which week applies to a given date.
 */
@Entity(tableName = "jobs")
data class Job(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "Job 1",
    val position: Int = 0,
    val hourlyRate: Double = 12.21,
    val taxCode: String = "1257L",
    val pensionScheme: String = PensionScheme.NET_PAY_ARRANGEMENT.name,
    val pensionPercent: Double = 5.0,
    val overtimeMultiplier: Double = 1.0,
    val workStartEpochDay: Long = 0L,
    val leaveEntitlementDays: Double = 28.0,
    val leaveYearStartMonth: Int = 1,
    val leaveYearStartDay: Int = 1,
    val scheduleCsv: String = "7.5,7.5,7.5,7.5,7.5,0.0,0.0",
    val rotationWeeks: Int = 1,
    val scheduleCsv2: String = "",
    val scheduleCsv3: String = "",
    val scheduleCsv4: String = "",
    val rotationAnchorEpochDay: Long = 0L,
    val pensionBasis: String = PensionBasis.GROSS.name,
    val studentLoanPlan: String = StudentLoanPlan.NONE.name,
    val hasPostgradLoan: Boolean = false,
    val ageBand: String = AgeBand.AGE_21_PLUS.name,
    val weekendMultiplier: Double = 1.0,
    val bankHolidayMultiplier: Double = 1.0,
    val taxBasis: String = TaxBasis.PERIOD.name,
    /** Empty = off (not auto-detected). Otherwise a [UkNation] name. */
    val bankHolidayNation: String = "",
    /** Payslip grouping: WEEKLY or MONTHLY; payday and cut-off (0 = default). */
    val payslipFrequency: String = PayFrequency.WEEKLY.name,
    val paydayValue: Int = 0,
    val cutOffValue: Int = 0,
    val sundayEnabled: Boolean = false,
    val sundayMode: String = AllowanceMode.PER_HOUR.name,
    val sundayRate: Double = 0.0,
    val nightEnabled: Boolean = false,
    val nightMode: String = AllowanceMode.PER_HOUR.name,
    val nightRate: Double = 0.0,
    val nightStartHour: Int = 22,
    val nightEndHour: Int = 6,
    val customAllowances: String = "",
    val paydayRule: String = PaydayRule.FIXED_DAY.name,
    val cutOffRule: String = CutOffRule.FIXED_DATE.name,
    val cutOffDaysBefore: Int = 0,
    val cycleAnchorEpochDay: Long = 0L,
    val weekendAdjust: Boolean = true,
    /** Separate job title and employer; [name] always holds the combined display label. */
    val jobTitle: String = "",
    val company: String = "",
    /** [UkNation] name for badges and payday shifting; England & Wales by default. */
    val bankHolidayRegion: String = UkNation.ENGLAND_WALES.name,
    val paydaySkipBankHolidays: Boolean = true,
    val showTakeHome: Boolean = true,
    val employeeNiEnabled: Boolean = true,
    val employeeNiRate: Double = 0.0
) {
    /** Label used everywhere a job is shown: "Title · Company", falling back to [name]. */
    val displayName: String get() = identityLabel(jobTitle, company).ifBlank { name }

    /** Copy with a new title/company; [name] is kept in sync so every screen shows the label. */
    fun withIdentity(title: String, company: String): Job {
        val t = title.trim().take(60); val c = company.trim().take(60)
        return copy(jobTitle = t, company = c, name = identityLabel(t, c).ifBlank { name })
    }

    fun paySettings(): PaySettings = PaySettings(
        hourlyRate = hourlyRate,
        payFrequency = PayFrequency.WEEKLY,
        taxCode = taxCode,
        pensionScheme = runCatching { PensionScheme.valueOf(pensionScheme) }.getOrDefault(PensionScheme.NET_PAY_ARRANGEMENT),
        pensionPercent = pensionPercent,
        pensionBasis = runCatching { PensionBasis.valueOf(pensionBasis) }.getOrDefault(PensionBasis.GROSS),
        overtimeMultiplier = overtimeMultiplier,
        weekendMultiplier = weekendMultiplier,
        bankHolidayMultiplier = bankHolidayMultiplier,
        bankHolidayNation = bankHolidayNation.takeIf { it.isNotBlank() }?.let { runCatching { UkNation.valueOf(it) }.getOrNull() },
        taxBasis = runCatching { TaxBasis.valueOf(taxBasis) }.getOrDefault(TaxBasis.PERIOD),
        workStartEpochDay = workStartEpochDay,
        leaveEntitlementDays = leaveEntitlementDays,
        leaveYearStartMonth = leaveYearStartMonth,
        leaveYearStartDay = leaveYearStartDay,
        studentLoanPlan = runCatching { StudentLoanPlan.valueOf(studentLoanPlan) }.getOrDefault(StudentLoanPlan.NONE),
        hasPostgradLoan = hasPostgradLoan,
        ageBand = runCatching { AgeBand.valueOf(ageBand) }.getOrDefault(AgeBand.AGE_21_PLUS),
        payslipFrequency = runCatching { PayFrequency.valueOf(payslipFrequency) }.getOrDefault(PayFrequency.WEEKLY),
        paydayValue = paydayValue.coerceIn(0, 31),
        cutOffValue = cutOffValue.coerceIn(0, 31),
        paydayRule = runCatching { PaydayRule.valueOf(paydayRule) }.getOrDefault(PaydayRule.FIXED_DAY),
        cutOffRule = runCatching { CutOffRule.valueOf(cutOffRule) }.getOrDefault(CutOffRule.FIXED_DATE),
        cutOffDaysBefore = cutOffDaysBefore.coerceIn(0, 60),
        cycleAnchorEpochDay = cycleAnchorEpochDay.coerceAtLeast(0L),
        weekendAdjust = weekendAdjust,
        bankHolidayRegion = runCatching { UkNation.valueOf(bankHolidayRegion) }.getOrDefault(UkNation.ENGLAND_WALES),
        paydaySkipBankHolidays = paydaySkipBankHolidays,
        showTakeHome = showTakeHome,
        employeeNiEnabled = employeeNiEnabled,
        employeeNiRate = employeeNiRate.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0,
        allowances = allowanceConfig()
    )

    fun allowanceConfig(): AllowanceConfig = AllowanceConfig(
        sunday = AllowanceRule(sundayEnabled, modeOf(sundayMode), sundayRate.safeRate()),
        night = AllowanceRule(nightEnabled, modeOf(nightMode), nightRate.safeRate()),
        nightStartHour = nightStartHour.coerceIn(0, 23),
        nightEndHour = nightEndHour.coerceIn(0, 23),
        custom = AllowanceConfig.decodeCustom(customAllowances)
    )

    private fun modeOf(s: String) = runCatching { AllowanceMode.valueOf(s) }.getOrDefault(AllowanceMode.PER_HOUR)
    private fun Double.safeRate() = if (isNaN() || this < 0.0) 0.0 else this

    /** Copy of this job with pay-slip and allowance fields taken from [s]. */
    fun withPayExtras(s: PaySettings): Job = copy(
        payslipFrequency = s.payslipFrequency.name, paydayValue = s.paydayValue, cutOffValue = s.cutOffValue,
        paydayRule = s.paydayRule.name, cutOffRule = s.cutOffRule.name, cutOffDaysBefore = s.cutOffDaysBefore,
        cycleAnchorEpochDay = s.cycleAnchorEpochDay, weekendAdjust = s.weekendAdjust,
        bankHolidayRegion = s.bankHolidayRegion.name, paydaySkipBankHolidays = s.paydaySkipBankHolidays,
        showTakeHome = s.showTakeHome, employeeNiEnabled = s.employeeNiEnabled, employeeNiRate = s.employeeNiRate,
        sundayEnabled = s.allowances.sunday.enabled, sundayMode = s.allowances.sunday.mode.name, sundayRate = s.allowances.sunday.rate,
        nightEnabled = s.allowances.night.enabled, nightMode = s.allowances.night.mode.name, nightRate = s.allowances.night.rate,
        nightStartHour = s.allowances.nightStartHour, nightEndHour = s.allowances.nightEndHour,
        customAllowances = AllowanceConfig.encodeCustom(s.allowances.custom)
    )

    fun schedule(): WeeklySchedule = parseCsv(scheduleCsv)

    /** Week [n] (1-based) of the pattern. Falls back to week 1 if [n] wasn't configured. */
    fun scheduleWeek(n: Int): WeeklySchedule = when (n) {
        2 -> scheduleCsv2.takeIf { it.isNotBlank() }?.let(::parseCsv) ?: schedule()
        3 -> scheduleCsv3.takeIf { it.isNotBlank() }?.let(::parseCsv) ?: schedule()
        4 -> scheduleCsv4.takeIf { it.isNotBlank() }?.let(::parseCsv) ?: schedule()
        else -> schedule()
    }

    /** This job's full repeating pattern, ready for the summary engine. */
    fun rota(): Rota {
        val n = rotationWeeks.coerceIn(1, 4)
        val weeks = (1..n).map { scheduleWeek(it) }
        val anchor = if (rotationAnchorEpochDay > 0L) rotationAnchorEpochDay else workStartEpochDay
        return Rota(weeks, anchor)
    }

    private fun parseCsv(csv: String): WeeklySchedule {
        val hours = csv.split(",").mapNotNull { it.trim().toDoubleOrNull() }
        return if (hours.size == 7) WeeklySchedule(hours) else WeeklySchedule()
    }

    companion object {
        fun identityLabel(title: String, company: String): String =
            listOf(title.trim(), company.trim()).filter { it.isNotEmpty() }.joinToString(" · ")

        fun scheduleToCsv(schedule: WeeklySchedule) = schedule.hours.joinToString(",")

        /** Build a Job row from a name + settings + schedule (single-week pattern). */
        fun from(id: Long, name: String, position: Int, settings: PaySettings, schedule: WeeklySchedule) = Job(
            id = id, name = name, position = position,
            hourlyRate = settings.hourlyRate,
            taxCode = settings.taxCode,
            pensionScheme = settings.pensionScheme.name,
            pensionPercent = settings.pensionPercent,
            overtimeMultiplier = settings.overtimeMultiplier,
            workStartEpochDay = settings.workStartEpochDay,
            leaveEntitlementDays = settings.leaveEntitlementDays,
            leaveYearStartMonth = settings.leaveYearStartMonth,
            leaveYearStartDay = settings.leaveYearStartDay,
            scheduleCsv = scheduleToCsv(schedule),
            pensionBasis = settings.pensionBasis.name,
            studentLoanPlan = settings.studentLoanPlan.name,
            hasPostgradLoan = settings.hasPostgradLoan,
            ageBand = settings.ageBand.name,
            weekendMultiplier = settings.weekendMultiplier,
            bankHolidayMultiplier = settings.bankHolidayMultiplier,
            taxBasis = settings.taxBasis.name,
            bankHolidayNation = settings.bankHolidayNation?.name ?: ""
        ).withPayExtras(settings)
    }
}
