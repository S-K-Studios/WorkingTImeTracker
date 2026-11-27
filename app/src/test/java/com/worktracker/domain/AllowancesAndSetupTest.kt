package com.worktracker.domain

import com.worktracker.data.BackupManager
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.RecordType
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.AllowanceConfig
import com.worktracker.pay.AllowanceMode
import com.worktracker.pay.AllowanceRule
import com.worktracker.pay.CustomAllowance
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.WeeklySchedule
import com.worktracker.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AllowancesAndSetupTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()
    private val sunday = d(2026, 11, 29)   // a Sunday
    private val monday = d(2026, 11, 23)
    private val config = TaxConfigSet.DEFAULT.forEpochDay(monday)

    private fun worked(day: Long, hours: Double = 8.0, night: Boolean = false, extra: Double = 0.0, custom: List<String> = emptyList()) =
        DayRecord(1L, day, RecordType.WORKED.name, hours, true, nightShift = night, extraPay = extra,
            customAllowances = AllowanceConfig.encodeNames(custom))

    // ---- (d) allowance calculation ----

    @Test
    fun allowancesDefaultToOffAndPayNothing() {
        val s = PaySettings(hourlyRate = 10.0)
        assertEquals(0.0, AllowanceEngine.forRecord(sunday, 8.0, worked(sunday, night = true), s).total, 1e-9)
    }

    @Test
    fun sundayPremiumPerHourPerShiftAndPercent() {
        fun sunPay(rule: AllowanceRule) = AllowanceEngine.forRecord(
            sunday, 8.0, worked(sunday), PaySettings(hourlyRate = 10.0, allowances = AllowanceConfig(sunday = rule))
        ).sunday
        assertEquals(16.0, sunPay(AllowanceRule(true, AllowanceMode.PER_HOUR, 2.0)), 1e-9)
        assertEquals(25.0, sunPay(AllowanceRule(true, AllowanceMode.PER_SHIFT, 25.0)), 1e-9)
        assertEquals(40.0, sunPay(AllowanceRule(true, AllowanceMode.PERCENT, 50.0)), 1e-9) // 8h × £10 × 50%
    }

    @Test
    fun sundayPremiumDoesNotApplyOnOtherDays() {
        val s = PaySettings(allowances = AllowanceConfig(sunday = AllowanceRule(true, AllowanceMode.PER_HOUR, 2.0)))
        assertEquals(0.0, AllowanceEngine.forRecord(monday, 8.0, worked(monday), s).sunday, 1e-9)
    }

    @Test
    fun nightAllowanceNeedsFlagAndCustomNeedsTick() {
        val cfg = AllowanceConfig(
            night = AllowanceRule(true, AllowanceMode.PER_HOUR, 1.5),
            custom = listOf(CustomAllowance("On-Call", AllowanceMode.PER_SHIFT, 20.0), CustomAllowance("Unsociable", AllowanceMode.PER_HOUR, 1.0))
        )
        val s = PaySettings(hourlyRate = 10.0, allowances = cfg)
        assertEquals(0.0, AllowanceEngine.forRecord(monday, 8.0, worked(monday), s).total, 1e-9)
        val t = AllowanceEngine.forRecord(monday, 8.0, worked(monday, night = true, custom = listOf("On-Call"), extra = 5.0), s)
        assertEquals(12.0, t.night, 1e-9)
        assertEquals(20.0, t.custom, 1e-9)
        assertEquals(5.0, t.adHoc, 1e-9)
        assertEquals(37.0, t.total, 1e-9)
    }

    @Test
    fun zeroNegativeAndNanRatesAreSafe() {
        val s = PaySettings(allowances = AllowanceConfig(
            sunday = AllowanceRule(true, AllowanceMode.PER_HOUR, 0.0),
            night = AllowanceRule(true, AllowanceMode.PERCENT, Double.NaN)
        ))
        assertEquals(0.0, AllowanceEngine.forRecord(sunday, 8.0, worked(sunday, night = true, extra = Double.NaN), s).total, 1e-9)
    }

    @Test
    fun allowancesAreAddedToWeekGrossAndShownSeparately() {
        val rota = Rota.single(WeeklySchedule(List(7) { 8.0 }))
        val base = PaySettings(hourlyRate = 10.0)
        val withA = base.copy(allowances = AllowanceConfig(sunday = AllowanceRule(true, AllowanceMode.PER_HOUR, 2.0)))
        val week = Dates.weekOf(monday)
        val recs = (week.startEpochDay until week.endEpochDayExclusive).map { worked(it) }
        val plain = SummaryEngine.weekSummary(week, recs, rota, base, config)
        val extra = SummaryEngine.weekSummary(week, recs, rota, withA, config)
        assertEquals(0.0, plain.allowances, 1e-9)
        assertEquals(16.0, extra.allowances, 1e-9)
        assertEquals(plain.gross + 16.0, extra.gross, 1e-6)
    }

    @Test
    fun pendingDaysEarnNoAllowances() {
        val rota = Rota.single(WeeklySchedule(List(7) { 8.0 }))
        val s = PaySettings(hourlyRate = 10.0, allowances = AllowanceConfig(sunday = AllowanceRule(true, AllowanceMode.PER_SHIFT, 30.0)))
        val week = Dates.weekOf(monday)
        val sum = SummaryEngine.weekSummary(week, emptyList(), rota, s, config)
        assertEquals(0.0, sum.allowances, 1e-9)
    }

    @Test
    fun payslipSummarySeparatesBaseFromAllowances() {
        val rota = Rota.single(WeeklySchedule(List(7) { 8.0 }))
        val s = PaySettings(hourlyRate = 10.0, allowances = AllowanceConfig(night = AllowanceRule(true, AllowanceMode.PER_SHIFT, 10.0)))
        val cfg = PayslipConfig(PayFrequency.WEEKLY, 5, 7)
        val period = PayPeriods.periodContaining(monday, cfg)
        val recs = period.range.days().mapIndexed { i, day -> worked(day, night = i < 2) }
        val sum = AllowanceEngine.summarisePayslip(period, recs, rota, s, config)
        assertEquals(20.0, sum.nightPay, 1e-9)
        assertEquals(560.0, sum.baseGross, 0.01) // 7 × 8h × £10
        assertEquals(580.0, sum.estimatedGross, 0.01)
    }

    @Test
    fun allowancesPersistThroughJobAndBackupRoundTrip() {
        val cfg = AllowanceConfig(
            sunday = AllowanceRule(true, AllowanceMode.PERCENT, 25.0),
            night = AllowanceRule(true, AllowanceMode.PER_HOUR, 1.25),
            custom = listOf(CustomAllowance("Bank Holiday", AllowanceMode.PERCENT, 50.0))
        )
        val settings = PaySettings(allowances = cfg, payslipFrequency = PayFrequency.MONTHLY, paydayValue = 28, cutOffValue = 20)
        val job = Job.from(1, "Job 1", 0, settings, WeeklySchedule())
        assertEquals(cfg, job.paySettings().allowances)
        assertEquals(PayFrequency.MONTHLY, job.paySettings().payslipFrequency)
        assertEquals(20, job.paySettings().cutOffValue)

        val rec = worked(sunday, night = true, extra = 12.5, custom = listOf("Bank Holiday")).copy(extraLabel = "Cover")
        val snap = BackupManager.import(BackupManager.export(BackupManager.Snapshot(listOf(job), listOf(rec), TaxConfigSet.DEFAULT, ReminderSettings())))
        assertEquals(cfg, snap.jobs.single().paySettings().allowances)
        assertEquals(28, snap.jobs.single().paySettings().paydayValue)
        val r = snap.records.single()
        assertTrue(r.nightShift); assertEquals(12.5, r.extraPay, 1e-9); assertEquals("Cover", r.extraLabel)
        assertEquals(listOf("Bank Holiday"), AllowanceConfig.decodeNames(r.customAllowances))
    }

    @Test
    fun customAllowanceNamesWithSeparatorsSurviveEncoding() {
        val list = listOf(CustomAllowance("On\u001fCall\u001e", AllowanceMode.PER_SHIFT, 5.0))
        val back = AllowanceConfig.decodeCustom(AllowanceConfig.encodeCustom(list))
        assertEquals(1, back.size); assertEquals(5.0, back[0].rate, 1e-9)
        assertEquals(emptyList<CustomAllowance>(), AllowanceConfig.decodeCustom("garbage"))
    }

    // ---- (b) 1–4 week pattern rendering and switching ----

    private fun weekN(n: Int) = WeeklySchedule(List(7) { n.toDouble() })

    private fun jobWithPattern(len: Int) = Job(
        scheduleCsv = Job.scheduleToCsv(weekN(1)), scheduleCsv2 = Job.scheduleToCsv(weekN(2)),
        scheduleCsv3 = Job.scheduleToCsv(weekN(3)), scheduleCsv4 = Job.scheduleToCsv(weekN(4)),
        rotationWeeks = len, rotationAnchorEpochDay = d(2026, 11, 23)
    )

    @Test
    fun rotaRendersExactlyTheSelectedNumberOfWeeks() {
        (1..4).forEach { n ->
            val rota = jobWithPattern(n).rota()
            assertEquals(n, rota.weeks.size)
            // week k of the pattern resolves to that week's hours and wraps after n weeks
            (0 until 8).forEach { w ->
                val monday = d(2026, 11, 23) + w * 7L
                assertEquals(((w % n) + 1).toDouble(), rota.forWeek(monday).expectedFor(0), 1e-9)
            }
        }
    }

    @Test
    fun oneWeekPatternIgnoresStoredLaterWeeks() {
        val rota = jobWithPattern(1).rota()
        assertEquals(1, rota.weeks.size)
        assertEquals(1.0, rota.expectedFor(d(2026, 12, 2)), 1e-9)
    }

    @Test
    fun switchingLengthKeepsWeekOneAndStoredWeeks() {
        var job = jobWithPattern(4)
        job = job.copy(rotationWeeks = 1)               // shrink (what setPatternLength does)
        assertEquals(weekN(1), job.schedule())
        job = job.copy(rotationWeeks = 3)               // grow again: weeks 2-3 still there
        assertEquals(weekN(2), job.scheduleWeek(2)); assertEquals(weekN(3), job.scheduleWeek(3))
    }

    @Test
    fun outOfRangeRotationWeeksAreCoerced() {
        assertEquals(1, Job(rotationWeeks = 0).rota().weeks.size)
        assertEquals(4, Job(rotationWeeks = 99).rota().weeks.size)
        assertEquals(1, Job(rotationWeeks = -3).rota().weeks.size)
    }

    // ---- (a) blank storage -> post-setup dashboard without crashing ----

    @Test
    fun blankDefaultsProduceADashboardWithoutThrowing() {
        val job = Job()
        val settings = job.paySettings(); val rota = job.rota()
        val week = Dates.weekOf(Dates.today())
        val cfgSet = TaxConfigSet.DEFAULT
        val cells = SummaryEngine.buildCells(week.days(), emptyMap(), rota, settings.workStartEpochDay)
        assertEquals(7, cells.size)
        SummaryEngine.weekSummary(week, emptyList(), rota, settings, cfgSet.forToday(), cfgSet)
        SummaryEngine.taxYearToDate(Dates.today(), emptyList(), rota, settings, cfgSet)
        PayPeriods.periodContaining(Dates.today(), settings.payslipConfig())
    }

    @Test
    fun legacyOrCorruptRowsNeverThrowOnLaunch() {
        val bad = Job(pensionScheme = "???", payslipFrequency = "DAILY", sundayMode = "x", customAllowances = "\u001e\u001f\u001e",
            paydayValue = 500, cutOffValue = -4, scheduleCsv = "garbage", nightStartHour = 99)
        val s = bad.paySettings(); bad.rota()
        assertEquals(PayFrequency.WEEKLY, s.payslipFrequency)
        assertEquals(31, s.paydayValue); assertEquals(0, s.cutOffValue)
        val rec = DayRecord(1L, d(2026, 11, 23), "SOMETHING_OLD", 8.0, true)
        assertEquals(RecordType.WORKED, rec.recordType) // used to throw IllegalArgumentException
        SummaryEngine.buildCells(listOf(rec.epochDay), mapOf(rec.epochDay to rec), bad.rota())
    }
}
