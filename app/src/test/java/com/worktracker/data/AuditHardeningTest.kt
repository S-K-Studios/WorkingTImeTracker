package com.worktracker.data

import com.worktracker.domain.WidgetPrivacy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 1.9.3 audit: backup-import validation, widget privacy rule, and the offline-privacy manifest guards. */
class AuditHardeningTest {
    private fun backup(jobs: String, records: String = "") =
        """{"backupVersion":2,"jobs":[$jobs],"records":[$records]}"""

    @Test fun nonFiniteOrAbsurdJobNumbersFallBackToDefaults() {
        val d = Job()
        val s = BackupManager.import(backup(
            """{"id":1,"name":"A","hourlyRate":"NaN","pensionPercent":-5,"overtimeMultiplier":1e308,
               "weekendMultiplier":"Infinity","employeeNiRate":250,"leaveEntitlementDays":-1}"""
        ))
        val j = s.jobs.single()
        assertEquals(d.hourlyRate, j.hourlyRate, 0.0)
        assertEquals(d.pensionPercent, j.pensionPercent, 0.0)
        assertEquals(d.overtimeMultiplier, j.overtimeMultiplier, 0.0)
        assertEquals(d.weekendMultiplier, j.weekendMultiplier, 0.0)
        assertEquals(d.employeeNiRate, j.employeeNiRate, 0.0)
        assertEquals(d.leaveEntitlementDays, j.leaveEntitlementDays, 0.0)
    }

    @Test fun validJobNumbersAreKept() {
        val j = BackupManager.import(backup("""{"id":1,"name":"A","hourlyRate":14.5,"pensionPercent":6,"overtimeMultiplier":1.5}""")).jobs.single()
        assertEquals(14.5, j.hourlyRate, 0.0); assertEquals(6.0, j.pensionPercent, 0.0); assertEquals(1.5, j.overtimeMultiplier, 0.0)
    }

    @Test fun anchorDatesAndLeaveYearAreClampedSoDateMathCannotThrow() {
        val j = BackupManager.import(backup(
            """{"id":1,"name":"A","workStartEpochDay":9000000000000,"rotationAnchorEpochDay":-5,"cycleAnchorEpochDay":9000000000000,
               "leaveYearStartMonth":99,"leaveYearStartDay":0,"rotationWeeks":50}"""
        )).jobs.single()
        for (d in listOf(j.workStartEpochDay, j.rotationAnchorEpochDay, j.cycleAnchorEpochDay)) {
            assertTrue(d in BackupManager.EPOCH_DAY_RANGE)
            java.time.LocalDate.ofEpochDay(d) // must not throw
        }
        assertEquals(12, j.leaveYearStartMonth); assertEquals(1, j.leaveYearStartDay); assertEquals(4, j.rotationWeeks)
    }

    @Test fun recordsWithImplausibleDaysOrUnknownJobsAreSkipped() {
        val s = BackupManager.import(backup(
            """{"id":1,"name":"A"}""",
            """{"jobId":1,"epochDay":20000,"type":"WORKED","hours":7.5},
               {"jobId":1,"epochDay":9000000000000,"type":"WORKED","hours":7.5},
               {"jobId":1,"epochDay":-3,"type":"WORKED","hours":7.5},
               {"jobId":99,"epochDay":20001,"type":"WORKED","hours":7.5}"""
        ))
        assertEquals(listOf(20000L), s.records.map { it.epochDay })
    }

    @Test fun badRateOverrideAndExtraPayAreDroppedOrClamped() {
        val r = BackupManager.import(backup(
            """{"id":1,"name":"A"}""",
            """{"jobId":1,"epochDay":20000,"type":"WORKED","hours":8,"rateOverride":"NaN","extraPay":-4},
               {"jobId":1,"epochDay":20001,"type":"WORKED","hours":8,"rateOverride":-2},
               {"jobId":1,"epochDay":20002,"type":"WORKED","hours":8,"rateOverride":16.25,"extraPay":12.5}"""
        )).records.associateBy { it.epochDay }
        assertNull(r[20000]!!.rateOverride); assertEquals(0.0, r[20000]!!.extraPay, 0.0)
        assertNull(r[20001]!!.rateOverride)
        assertEquals(16.25, r[20002]!!.rateOverride!!, 0.0); assertEquals(12.5, r[20002]!!.extraPay, 0.0)
    }

    @Test fun jobsWithoutAnIdGetOneSoTheirRecordsStayLinked() {
        val s = BackupManager.import(backup("""{"name":"A"}""", """{"epochDay":20000,"type":"WORKED","hours":7}"""))
        val id = s.jobs.single().id
        assertTrue(id > 0L)
        assertEquals(id, s.records.single().jobId)
    }

    @Test fun widgetShowsNoMoneyWhileAppLockIsOnAndGrossWhenTakeHomeIsOff() {
        assertNull(WidgetPrivacy.figure(appLockEnabled = true, showTakeHome = true, gross = 500.0, takeHome = 400.0))
        assertNull(WidgetPrivacy.figure(true, false, 500.0, 400.0))
        val th = WidgetPrivacy.figure(false, true, 500.0, 400.0)!!
        assertEquals(400.0, th.amount, 0.0); assertTrue(th.label.contains("est", ignoreCase = true))
        val g = WidgetPrivacy.figure(false, false, 500.0, 400.0)!!
        assertEquals(500.0, g.amount, 0.0); assertEquals("Gross pay", g.label)
    }

    // ---- offline-privacy guards (read the real manifest / backup rules, so a regression fails the build) ----
    private fun res(path: String): String {
        val f = listOf(File("src/main/$path"), File("app/src/main/$path")).first { it.exists() }
        return f.readText()
    }

    @Test fun manifestHasNoInternetPermissionAndOnlyTheLauncherIsExported() {
        val m = res("AndroidManifest.xml")
        assertFalse("INTERNET permission must never be added", m.contains("android.permission.INTERNET"))
        assertFalse(m.contains("ACCESS_NETWORK_STATE"))
        assertEquals("only MainActivity (launcher) may be exported", 1, Regex("""android:exported="true"""").findAll(m).count())
        assertTrue(m.contains("""android:name=".MainActivity"""") && m.indexOf("""exported="true"""") > m.indexOf(".MainActivity"))
    }

    @Test fun cloudAutoBackupIsDisabledForEveryDomain() {
        val rules = res("res/xml/data_extraction_rules.xml")
        val cloud = rules.substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        assertFalse("no include inside cloud-backup", cloud.contains("<include"))
        for (d in listOf("root", "file", "database", "sharedpref", "external")) assertTrue("cloud excludes $d", cloud.contains("""domain="$d""""))
        val legacy = res("res/xml/backup_rules.xml")
        assertFalse(legacy.contains("<include"))
        for (d in listOf("root", "file", "database", "sharedpref", "external")) assertTrue("legacy excludes $d", legacy.contains("""domain="$d""""))
        assertNotNull(rules)
    }
}
