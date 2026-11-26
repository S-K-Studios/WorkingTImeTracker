package com.worktracker.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSanitiseTest {

    private fun backup(records: String) =
        """{"backupVersion":2,"jobs":[{"id":1,"name":"A"}],"records":[$records]}"""

    @Test
    fun unknownRecordType_isSkippedNotImportedAsCrashBomb() {
        val s = BackupManager.import(backup(
            """{"jobId":1,"epochDay":20000,"type":"WORKED","hours":8},
               {"jobId":1,"epochDay":20001,"type":"NOPE","hours":8}"""
        ))
        assertEquals(1, s.records.size)
        assertEquals("WORKED", s.records[0].type)
    }

    @Test
    fun outOfRangeValues_areClamped() {
        val s = BackupManager.import(backup(
            """{"jobId":1,"epochDay":20000,"type":"WORKED","hours":99,"breakMinutes":-5}"""
        ))
        assertEquals(24.0, s.records[0].hours, 0.0)
        assertEquals(0, s.records[0].breakMinutes)
    }
}
