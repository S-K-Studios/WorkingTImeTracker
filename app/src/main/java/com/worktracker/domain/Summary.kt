package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.RecordType
import com.worktracker.pay.PayCalculator
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxBasis
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.DayRange
import com.worktracker.util.Dates
import kotlin.math.min

enum class DayStatus { WORKED_CONFIRMED, WORKED_PENDING, ANNUAL_LEAVE, SICK, BANK_HOLIDAY, INDUCTION, REST }

/** One day in a week view: its schedule expectation and what (if anything) was recorded. */
data class DayCell(
    val epochDay: Long,
    val status: DayStatus,
    val expectedHours: Double,
    val hours: Double,
    val record: DayRecord?
) {
    /** Hours that actually pay: worked hours net of the unpaid break. */
    val paidHours: Double get() = record?.paidHours ?: hours
}

data class PeriodSummary(
    val expectedHours: Double,
    val workedHours: Double,
    val annualLeaveHours: Double,
    val bankHolidayHours: Double,
    val inductionHours: Double,
    val sickDays: Int,
    val pendingHours: Double,
    val gross: Double,
    val ssp: Double,
    val incomeTax: Double,
    val nationalInsurance: Double,
    val pension: Double,
    val studentLoan: Double = 0.0,
    /** Sunday / night / custom / ad-hoc allowances; already included in [gross]. */
    val allowances: Double = 0.0
) {
    val takeHome: Double get() = gross - incomeTax - nationalInsurance - pension - studentLoan
    val totalDeductions: Double get() = incomeTax + nationalInsurance + pension + studentLoan

    companion object {
        val EMPTY = PeriodSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
    }
}

object SummaryEngine {

    fun rateFor(record: DayRecord?, settings: PaySettings): Double =
        record?.rateOverride ?: settings.hourlyRate

    /**
     * Build day cells for a list of days, pre-filling from the rota (which may repeat over
     * several weeks). Days before [workStartEpochDay] (when set, i.e. > 0) are not pre-filled —
     * they carry no expectation.
     */
    fun buildCells(
        days: List<Long>,
        records: Map<Long, DayRecord>,
        rota: Rota,
        workStartEpochDay: Long = 0L
    ): List<DayCell> =
        days.map { day ->
            val beforeStart = workStartEpochDay > 0L && day < workStartEpochDay
            val expected = if (beforeStart) 0.0 else rota.expectedFor(day)
            val rec = records[day]
            when (rec?.recordType) {
                RecordType.WORKED -> DayCell(day,
                    if (rec.confirmed) DayStatus.WORKED_CONFIRMED else DayStatus.WORKED_PENDING,
                    expected, rec.hours, rec)
                RecordType.ANNUAL_LEAVE -> DayCell(day, DayStatus.ANNUAL_LEAVE, expected, rec.hours, rec)
                RecordType.SICK -> DayCell(day, DayStatus.SICK, expected, rec.hours, rec)
                RecordType.BANK_HOLIDAY -> DayCell(day, DayStatus.BANK_HOLIDAY, expected, rec.hours, rec)
                RecordType.INDUCTION -> DayCell(day, DayStatus.INDUCTION, expected, rec.hours, rec)
                null -> if (expected > 0.0)
                    DayCell(day, DayStatus.WORKED_PENDING, expected, expected, null)
                else
                    DayCell(day, DayStatus.REST, expected, 0.0, null)
            }
        }

    fun weekSummary(
        range: DayRange,
        allRecords: List<DayRecord>,
        rota: Rota,
        settings: PaySettings,
        config: TaxYearConfig,
        configSet: TaxConfigSet? = null
    ): PeriodSummary {
        val byDay = allRecords.associateBy { it.epochDay }
        val cells = buildCells(range.days(), byDay, rota, settings.workStartEpochDay)
        val schedule = rota.forWeek(range.startEpochDay)
        val cumulative = cumulativeContextFor(range.startEpochDay, allRecords, rota, settings, configSet)
        return payForWeek(cells, schedule, settings, config, cumulative)
    }

    /**
     * A month: PAYE and SSP are weekly, so group the month's days by week and sum each
     * week's figures. Only days within the month are counted.
     */
    fun monthSummary(
        range: DayRange,
        allRecords: List<DayRecord>,
        rota: Rota,
        settings: PaySettings,
        config: TaxYearConfig,
        configSet: TaxConfigSet? = null
    ): PeriodSummary {
        val byDay = allRecords.associateBy { it.epochDay }
        val weeks = range.days().groupBy { Dates.weekOf(it).startEpochDay }
        var acc = PeriodSummary.EMPTY
        for ((weekStart, days) in weeks) {
            val cells = buildCells(days, byDay, rota, settings.workStartEpochDay)
            val cumulative = cumulativeContextFor(weekStart, allRecords, rota, settings, configSet)
            acc = acc + payForWeek(cells, rota.forWeek(weekStart), settings, config, cumulative)
        }
        return acc
    }

    /** Totals for the current UK tax year up to and including the week of [todayEpochDay]. */
    fun taxYearToDate(
        todayEpochDay: Long,
        allRecords: List<DayRecord>,
        rota: Rota,
        settings: PaySettings,
        configSet: TaxConfigSet
    ): PeriodSummary {
        val startYear = TaxConfigSet.ukTaxYearStart(todayEpochDay)
        val start = java.time.LocalDate.of(startYear, 4, 6).toEpochDay()
        var weekStart = Dates.weekOf(start).startEpochDay
        val lastWeekStart = Dates.weekOf(todayEpochDay).startEpochDay
        var acc = PeriodSummary.EMPTY
        while (weekStart <= lastWeekStart) {
            val range = DayRange(weekStart, weekStart + 7)
            acc = acc + weekSummary(range, allRecords, rota, settings, configSet.forEpochDay(weekStart), configSet)
            weekStart += 7
        }
        return acc
    }

    /** Combined tax-year-to-date across all jobs. */
    fun taxYearToDateCombined(
        todayEpochDay: Long,
        allRecords: List<DayRecord>,
        jobs: List<Job>,
        configSet: TaxConfigSet
    ): PeriodSummary = jobs.fold(PeriodSummary.EMPTY) { acc, job ->
        acc + taxYearToDate(todayEpochDay, allRecords.filter { it.jobId == job.id }, job.rota(), job.paySettings(), configSet)
    }

    /** Combined summary across all jobs for a week (each job uses its own schedule/settings). */
    fun combinedWeek(
        range: DayRange, allRecords: List<DayRecord>, jobs: List<Job>, config: TaxYearConfig,
        configSet: TaxConfigSet? = null
    ): PeriodSummary =
        jobs.fold(PeriodSummary.EMPTY) { acc, job ->
            acc + weekSummary(range, allRecords.filter { it.jobId == job.id }, job.rota(), job.paySettings(), config, configSet)
        }

    /** Combined summary across all jobs for a month. */
    fun combinedMonth(
        range: DayRange, allRecords: List<DayRecord>, jobs: List<Job>, config: TaxYearConfig,
        configSet: TaxConfigSet? = null
    ): PeriodSummary =
        jobs.fold(PeriodSummary.EMPTY) { acc, job ->
            acc + monthSummary(range, allRecords.filter { it.jobId == job.id }, job.rota(), job.paySettings(), config, configSet)
        }

    /** Gross pay (incl. SSP) for one week's worth of cells, before any deductions. */
    private fun grossForWeek(cells: List<DayCell>, schedule: WeeklySchedule, settings: PaySettings, config: TaxYearConfig): Double {
        val mult = settings.overtimeMultiplier
        // Only computed when the job has opted into auto-detecting bank holidays worked — for
        // shift workers who are scheduled to work them, as opposed to marking a day BANK_HOLIDAY
        // (paid but not worked, e.g. an office job that's simply closed that day).
        val autoBankHolidays: Set<Long> = settings.bankHolidayNation?.let { nation ->
            val firstDay = cells.firstOrNull()?.epochDay ?: return@let emptySet()
            val lastDay = cells.last().epochDay
            // A week can straddle 6 April, so look up both tax years it touches.
            (TaxConfigSet.ukTaxYearStart(firstDay)..TaxConfigSet.ukTaxYearStart(lastDay))
                .flatMap { BankHolidays.forTaxYear(it, nation) }.map { it.toEpochDay() }.toSet()
        } ?: emptySet()
        val hoursGross = cells.sumOf { c ->
            val rate = rateFor(c.record, settings)
            when (c.status) {
                // Worked days: paid hours beyond the day's scheduled hours are paid at the overtime
                // rate. Scheduled hours get the bank holiday rate if worked on one (and that's been
                // opted into), otherwise the weekend rate on a Saturday/Sunday, otherwise normal.
                DayStatus.WORKED_CONFIRMED -> {
                    val normal = minOf(c.paidHours, c.expectedHours)
                    val overtime = (c.paidHours - c.expectedHours).coerceAtLeast(0.0)
                    val premiumMult = when {
                        c.epochDay in autoBankHolidays -> settings.bankHolidayMultiplier
                        Dates.mondayIndex(c.epochDay) >= 5 -> settings.weekendMultiplier
                        else -> 1.0
                    }
                    normal * rate * premiumMult + overtime * rate * mult
                }
                DayStatus.BANK_HOLIDAY -> c.hours * rate * settings.bankHolidayMultiplier
                // Annual leave and induction pay at the normal rate.
                DayStatus.ANNUAL_LEAVE, DayStatus.INDUCTION -> c.hours * rate
                else -> 0.0
            }
        }
        val sickDays = cells.count { it.status == DayStatus.SICK && it.expectedHours > 0.0 }
        return hoursGross + sspForWeek(sickDays, schedule, settings, config) +
            AllowanceEngine.forCells(cells, settings).total
    }

    /** Context needed for cumulative-basis Income Tax: taxable pay banked so far this tax year, and which week this is. */
    private data class CumulativeContext(val taxablePayBefore: Double, val weekNumber: Int)

    /**
     * Sums this job's taxable pay for every week from the tax year start up to (not including)
     * [weekStartEpochDay], to support the cumulative Income Tax basis. Returns null when the job
     * isn't on the cumulative basis or no [configSet] was supplied (falls back to period basis).
     */
    private fun cumulativeContextFor(
        weekStartEpochDay: Long,
        allRecords: List<DayRecord>,
        rota: Rota,
        settings: PaySettings,
        configSet: TaxConfigSet?
    ): CumulativeContext? {
        if (settings.taxBasis != TaxBasis.CUMULATIVE || configSet == null) return null
        val startYear = TaxConfigSet.ukTaxYearStart(weekStartEpochDay)
        val taxYearStart = java.time.LocalDate.of(startYear, 4, 6).toEpochDay()
        val byDay = allRecords.associateBy { it.epochDay }
        var ws = Dates.weekOf(taxYearStart).startEpochDay
        var weekNumber = 0
        var taxablePayBefore = 0.0
        while (ws < weekStartEpochDay) {
            weekNumber++
            val weekConfig = configSet.forEpochDay(ws)
            val weekSchedule = rota.forWeek(ws)
            val cells = buildCells(DayRange(ws, ws + 7).days(), byDay, rota, settings.workStartEpochDay)
            val gross = grossForWeek(cells, weekSchedule, settings, weekConfig)
            val pension = PayCalculator.pensionFor(gross, settings, weekConfig)
            taxablePayBefore += PayCalculator.taxablePayFor(gross, pension, settings)
            ws += 7
        }
        weekNumber++ // this week
        return CumulativeContext(taxablePayBefore, weekNumber)
    }

    /** Compute gross (incl. SSP) and PAYE for one pay week's worth of cells. */
    private fun payForWeek(
        cells: List<DayCell>,
        schedule: WeeklySchedule,
        settings: PaySettings,
        config: TaxYearConfig,
        cumulative: CumulativeContext? = null
    ): PeriodSummary {
        val expected = cells.sumOf { it.expectedHours }
        // Worked hours are net of the unpaid break (paidHours).
        val worked = cells.filter { it.status == DayStatus.WORKED_CONFIRMED }.sumOf { it.paidHours }
        val leave = cells.filter { it.status == DayStatus.ANNUAL_LEAVE }.sumOf { it.hours }
        val bankHoliday = cells.filter { it.status == DayStatus.BANK_HOLIDAY }.sumOf { it.hours }
        val induction = cells.filter { it.status == DayStatus.INDUCTION }.sumOf { it.hours }
        val sickDays = cells.count { it.status == DayStatus.SICK }
        val pending = cells.filter { it.status == DayStatus.WORKED_PENDING }.sumOf { it.hours }

        val ssp = sspForWeek(cells.count { it.status == DayStatus.SICK && it.expectedHours > 0.0 }, schedule, settings, config)
        // SSP is part of gross. Per gov.uk auto-enrolment qualifying earnings (Pensions Act 2008),
        // statutory sick pay is included in the pension base, so pension is taken on gross incl. SSP.
        val gross = grossForWeek(cells, schedule, settings, config)
        val b = if (cumulative != null)
            PayCalculator.forPeriodCumulative(gross, cumulative.taxablePayBefore, cumulative.weekNumber, settings, config)
        else
            PayCalculator.forPeriod(gross, settings, config)

        return PeriodSummary(
            expectedHours = expected,
            workedHours = worked,
            annualLeaveHours = leave,
            bankHolidayHours = bankHoliday,
            inductionHours = induction,
            sickDays = sickDays,
            pendingHours = pending,
            gross = b.gross,
            ssp = round2(ssp),
            incomeTax = b.incomeTax,
            nationalInsurance = b.nationalInsurance,
            pension = b.pension,
            studentLoan = b.studentLoan,
            allowances = round2(AllowanceEngine.forCells(cells, settings).total)
        )
    }

    /**
     * Statutory Sick Pay for the week: lower of the flat weekly rate or 80% of average
     * weekly earnings (approximated as normal expected weekly pay), spread across the
     * week's working days. No waiting days from 6 Apr 2026.
     */
    private fun sspForWeek(
        sickDays: Int,
        schedule: WeeklySchedule,
        settings: PaySettings,
        config: TaxYearConfig
    ): Double {
        if (sickDays <= 0) return 0.0
        val workingDays = schedule.workingDaysPerWeek
        if (workingDays <= 0) return 0.0
        val awe = schedule.weeklyTotal * settings.hourlyRate
        val weeklySsp = min(config.sspWeeklyRate, config.sspPercentOfAwe * awe)
        val dailySsp = weeklySsp / workingDays
        return dailySsp * min(sickDays, workingDays)
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0

    private operator fun PeriodSummary.plus(o: PeriodSummary) = PeriodSummary(
        expectedHours = expectedHours + o.expectedHours,
        workedHours = workedHours + o.workedHours,
        annualLeaveHours = annualLeaveHours + o.annualLeaveHours,
        bankHolidayHours = bankHolidayHours + o.bankHolidayHours,
        inductionHours = inductionHours + o.inductionHours,
        sickDays = sickDays + o.sickDays,
        pendingHours = pendingHours + o.pendingHours,
        gross = gross + o.gross,
        ssp = ssp + o.ssp,
        incomeTax = incomeTax + o.incomeTax,
        nationalInsurance = nationalInsurance + o.nationalInsurance,
        pension = pension + o.pension,
        studentLoan = studentLoan + o.studentLoan,
        allowances = allowances + o.allowances
    )
}
