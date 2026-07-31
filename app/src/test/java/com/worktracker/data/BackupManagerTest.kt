package com.worktracker.data

import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManagerTest {

    @Test
    fun exportThenImport_roundTripsAllData() {
        val snapshot = BackupManager.Snapshot(
            records = listOf(
                DayRecord(20000, RecordType.WORKED.name, 7.5, confirmed = true, note = "shift, with comma"),
                DayRecord(20001, RecordType.ANNUAL_LEAVE.name, 8.0, confirmed = true),
                DayRecord(20002, RecordType.SICK.name, 7.5, confirmed = true, rateOverride = 15.5)
            ),
            settings = PaySettings(
                hourlyRate = 13.75, taxCode = "1100L",
                pensionScheme = PensionScheme.SALARY_SACRIFICE, pensionPercent = 6.0,
                leaveEntitlementDays = 25.0, leaveYearStartMonth = 4, leaveYearStartDay = 6
            ),
            config = TaxYearConfig(sspWeeklyRate = 123.25),
            schedule = WeeklySchedule(listOf(8.0, 8.0, 8.0, 8.0, 6.0, 0.0, 0.0))
        )

        val restored = BackupManager.import(BackupManager.export(snapshot))

        assertEquals(snapshot.records, restored.records)
        assertEquals(snapshot.settings, restored.settings)
        assertEquals(snapshot.config, restored.config)
        assertEquals(snapshot.schedule, restored.schedule)
    }

    @Test
    fun import_toleratesMissingFields() {
        val restored = BackupManager.import("""{"backupVersion":1,"records":[]}""")
        assertEquals(PaySettings(), restored.settings)
        assertEquals(TaxYearConfig(), restored.config)
        assertEquals(WeeklySchedule(), restored.schedule)
        assertEquals(0, restored.records.size)
    }
}
