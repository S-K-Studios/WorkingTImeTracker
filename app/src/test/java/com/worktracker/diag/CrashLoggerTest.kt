package com.worktracker.diag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashLoggerTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun logger() = CrashLogger(tmp.newFolder("diag"), "1.6.0.0.0", "Test Device, Android 14 (API 34)")

    @Test
    fun recordsEntryWithVersionDeviceScreenAndStack() {
        val l = logger()
        l.record(IllegalArgumentException("boom"), fatal = true, screen = "setup/step-3", thread = "main")
        val e = l.readEntries().single()
        assertEquals("1.6.0.0.0", e.appVersion)
        assertEquals("setup/step-3", e.screen)
        assertTrue(e.type.endsWith("IllegalArgumentException"))
        assertTrue(e.stack.contains("CrashLoggerTest"))
        assertTrue(l.report().contains("Android 14"))
        assertTrue(l.hasUnseenCrash())
    }

    @Test
    fun nonFatalDoesNotRaiseBanner_andMarkSeenClearsIt() {
        val l = logger()
        l.record(RuntimeException("x"), fatal = false, screen = "s")
        assertFalse(l.hasUnseenCrash())
        l.record(RuntimeException("y"), fatal = true, screen = "s")
        assertTrue(l.hasUnseenCrash())
        l.markSeen()
        assertFalse(l.hasUnseenCrash())
    }

    @Test
    fun rotationKeepsFileUnder200KbAndDropsOldest() {
        val l = logger()
        repeat(400) { i ->
            l.record(RuntimeException("entry-$i " + "x".repeat(250)), fatal = false, screen = "s")
        }
        assertTrue("size ${l.sizeBytes()}", l.sizeBytes() <= CrashLogger.MAX_BYTES)
        val entries = l.readEntries()
        assertTrue(entries.size in 2..399)
        assertTrue(entries.last().message.startsWith("entry-399"))
        assertFalse(entries.any { it.message.startsWith("entry-0 ") })
    }

    @Test
    fun messageIsTruncatedSoLongPersonalTextIsNotStored() {
        val l = logger()
        l.record(RuntimeException("n".repeat(5000)), fatal = false, screen = "s")
        assertTrue(l.readEntries().single().message.length <= 300)
    }

    @Test
    fun exportFileContainsReportAndClearRemovesEverything() {
        val l = logger()
        l.record(RuntimeException("exported"), fatal = true, screen = "s")
        val f = l.exportFile()
        assertTrue(f.readText().contains("exported"))
        l.clear()
        assertTrue(l.readEntries().isEmpty())
        assertFalse(l.hasUnseenCrash())
        assertTrue(l.report().contains("No crash"))
    }

    @Test
    fun corruptLogFileNeverCrashesTheLogger() {
        val dir = tmp.newFolder("bad")
        java.io.File(dir, CrashLogger.LOG_NAME).writeText("{not json")
        val l = CrashLogger(dir, "v", "d")
        l.record(RuntimeException("after"), fatal = false, screen = "s")
        assertEquals(1, l.readEntries().size)
    }
}
