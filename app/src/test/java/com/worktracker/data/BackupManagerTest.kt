package com.worktracker.data

import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManagerTest {

    @Test
    fun exportThenImport_roundTripsAllData() {
        val snapshot = BackupManager.Snapshot(
            jobs = listOf(
                Job(id = 1, name = "Cafe", position = 0, hourlyRate = 12.5, taxCode = "1257L",
                    scheduleCsv = "8.0,8.0,8.0,0.0,0.0,0.0,0.0"),
                Job(id = 2, name = "Bar", position = 1, hourlyRate = 11.44, taxCode = "BR",
                    pensionPercent = 0.0, workStartEpochDay = 20000L, scheduleCsv = "0.0,0.0,0.0,6.0,6.0,8.0,0.0",
                    rotationWeeks = 2, scheduleCsv2 = "4.0,4.0,4.0,4.0,4.0,0.0,0.0", rotationAnchorEpochDay = 19999L,
                    pensionBasis = "QUALIFYING_EARNINGS", studentLoanPlan = "PLAN_2", hasPostgradLoan = true,
                    ageBand = "UNDER_18")
            ),
            records = listOf(
                DayRecord(1, 20000, RecordType.WORKED.name, 8.0, confirmed = true, note = "opening, busy"),
                DayRecord(2, 20003, RecordType.INDUCTION.name, 6.0, confirmed = true),
                DayRecord(1, 20001, RecordType.SICK.name, 8.0, confirmed = true, rateOverride = 15.0)
            ),
            configSet = TaxConfigSet(listOf(
                TaxYearConfig(taxYearStart = 2026, sspWeeklyRate = 123.25),
                TaxYearConfig(
                    taxYearStart = 2027, sspWeeklyRate = 130.0, personalAllowance = 13000.0,
                    // Away from defaults so a field silently dropped during (de)serialisation fails this test.
                    studentLoanPlan1Threshold = 27_000.0, qualifyingEarningsLower = 6_500.0, nmwUnder18 = 8.0
                )
            )),
            reminders = ReminderSettings(dailyConfirm = true, reminderHour = 9, weeklyDayIndex = 5)
        )

        val restored = BackupManager.import(BackupManager.export(snapshot))

        assertEquals(snapshot.jobs, restored.jobs)
        assertEquals(snapshot.records, restored.records)
        assertEquals(snapshot.configSet, restored.configSet)
        assertEquals(snapshot.reminders, restored.reminders)
    }

    @Test
    fun import_toleratesMissingFields() {
        val restored = BackupManager.import("""{"backupVersion":2,"jobs":[],"records":[]}""")
        assertEquals(0, restored.jobs.size)
        assertEquals(0, restored.records.size)
        assertEquals(TaxConfigSet.DEFAULT, restored.configSet)
        assertEquals(ReminderSettings(), restored.reminders)
    }
}
