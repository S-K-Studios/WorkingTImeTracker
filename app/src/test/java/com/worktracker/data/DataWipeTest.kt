package com.worktracker.data

import android.content.SharedPreferences
import com.worktracker.notify.ReminderSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Minimal in-memory SharedPreferences so SettingsStore can be tested on the JVM. */
class FakePrefs : SharedPreferences {
    val map = mutableMapOf<String, Any?>()
    override fun getAll(): MutableMap<String, *> = map
    override fun getString(key: String, def: String?) = map[key] as String? ?: def
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, def: MutableSet<String>?) = map[key] as MutableSet<String>? ?: def
    override fun getInt(key: String, def: Int) = map[key] as Int? ?: def
    override fun getLong(key: String, def: Long) = map[key] as Long? ?: def
    override fun getFloat(key: String, def: Float) = map[key] as Float? ?: def
    override fun getBoolean(key: String, def: Boolean) = map[key] as Boolean? ?: def
    override fun contains(key: String) = map.containsKey(key)
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var clear = false
        override fun putString(k: String, v: String?) = apply { pending[k] = v }
        override fun putStringSet(k: String, v: MutableSet<String>?) = apply { pending[k] = v }
        override fun putInt(k: String, v: Int) = apply { pending[k] = v }
        override fun putLong(k: String, v: Long) = apply { pending[k] = v }
        override fun putFloat(k: String, v: Float) = apply { pending[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { pending[k] = v }
        override fun remove(k: String) = apply { pending[k] = null }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean { flush(); return true }
        override fun apply() { flush() }
        private fun flush() {
            if (clear) map.clear()
            pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
        }
    }
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
}

class DataWipeTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun populated(): Pair<FakePrefs, SettingsStore> {
        val prefs = FakePrefs()
        val s = SettingsStore(prefs)
        s.setOnboarded()
        s.setCurrentJobId(7L)
        s.setAppLockEnabled(true)
        s.updateReminders(ReminderSettings(dailyConfirm = true, weeklyConfirm = true, reminderHour = 9))
        prefs.edit().putString("hourly_rate", "15.5").putString("tax_code", "BR").putLong("work_start_epoch_day", 20000L).apply() // legacy keys
        return prefs to SettingsStore(prefs).also { check(it.onboarded.value) }
    }

    @Test
    fun clearAllErasesEveryPersistedSettingAndResetsInMemoryState() {
        val (prefs, store) = populated()
        assertTrue(store.onboarded.value); assertEquals(7L, store.currentJobId.value)
        assertTrue(prefs.map.isNotEmpty())

        store.clearAll()

        assertTrue("nothing may remain in storage: ${prefs.map}", prefs.map.isEmpty())
        assertFalse(store.onboarded.value)
        assertEquals(0L, store.currentJobId.value)
        assertFalse(store.appLockEnabled.value)
        assertEquals(ReminderSettings(), store.reminders.value)
        // A fresh store over the same (now empty) storage starts at the welcome/setup experience.
        val reopened = SettingsStore(prefs)
        assertFalse(reopened.onboarded.value)
        assertEquals(0L, reopened.currentJobId.value)
        assertEquals(12.21, reopened.legacyPaySettings().hourlyRate, 1e-9) // legacy values gone -> defaults
        assertEquals("1257L", reopened.legacyPaySettings().taxCode)
    }

    @Test
    fun wiperRunsEveryStepInOrderDatabaseBeforeSettings() = runBlocking {
        val order = mutableListOf<String>()
        val w = DataWiper(
            clearDatabase = { order += "db" }, clearSettings = { order += "settings" },
            cancelReminders = { order += "reminders" }, clearExportFiles = { order += "files" },
            refreshWidget = { order += "widget" }
        )
        val r = w.wipe()
        assertTrue(r.success)
        assertEquals(listOf("reminders", "db", "files", "settings"), order.filter { it != "widget" })
        assertEquals("settings (onboarding flag) must run last", "settings", order.last())
    }

    @Test
    fun oneFailingStepDoesNotStopTheRestAndIsReported() = runBlocking {
        val ran = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val w = DataWiper(
            clearDatabase = { error("disk full") }, clearSettings = { ran += "settings" },
            cancelReminders = { ran += "reminders" }, clearExportFiles = { ran += "files" },
            refreshWidget = { ran += "widget" }
        )
        val r = w.wipe { step, _ -> errors += step }
        assertFalse(r.success)
        assertEquals(listOf("database"), r.failedSteps)
        assertEquals(listOf("database"), errors)
        assertEquals(setOf("reminders", "files", "settings", "widget"), ran.toSet()) // settings still wiped
        assertEquals("settings", ran.last())
    }

    @Test
    fun exportFilesAreDeletedButDirectoryKept() {
        val dir = tmp.newFolder("exports")
        java.io.File(dir, "worktracker_export.xlsx").writeText("pay data")
        java.io.File(dir, "sub").mkdirs(); java.io.File(dir, "sub/a.csv").writeText("x")
        DataWiper.deleteContents(dir)
        assertTrue(dir.exists()); assertEquals(0, dir.listFiles()!!.size)
        DataWiper.deleteContents(java.io.File(dir, "missing")) // absent dir is fine
    }

    @Test
    fun fullWipeLeavesNoFilesKeysNotificationsOrDiagnostics() = runBlocking {
        val prefs = FakePrefs()
        val store = SettingsStore(prefs).apply { setOnboarded(); setCurrentJobId(3L); setAppLockEnabled(true) }
        prefs.edit().putString("some_future_key", "x").apply()
        val cache = tmp.newFolder("cache"); val exports = java.io.File(cache, "exports").apply { mkdirs() }
        java.io.File(exports, "pay.xlsx").writeText("p"); java.io.File(cache, "stray.tmp").writeText("s")
        val diag = tmp.newFolder("diagnostics")
        java.io.File(diag, "crash.log").writeText("trace"); java.io.File(diag, "crash_unseen.flag").writeText("1")
        val datastore = tmp.newFolder("datastore"); java.io.File(datastore, "glance.pb").writeText("w")
        var dismissed = false; var cancelled = false; var db = false
        val r = DataWiper(
            clearDatabase = { db = true }, clearSettings = { store.clearAll() },
            cancelReminders = { cancelled = true },
            clearExportFiles = { DataWiper.deleteContents(exports) }, refreshWidget = {},
            clearDiagnostics = { DataWiper.deleteContents(diag) },
            clearOtherFiles = { DataWiper.deleteContents(cache); DataWiper.deleteContents(datastore) },
            dismissNotifications = { dismissed = true }
        ).wipe()
        assertTrue(r.success); assertTrue(db && cancelled && dismissed)
        assertTrue("prefs: ${prefs.map}", prefs.map.isEmpty())
        assertEquals(0, cache.listFiles()!!.size); assertEquals(0, diag.listFiles()!!.size); assertEquals(0, datastore.listFiles()!!.size)
        assertFalse(store.onboarded.value); assertEquals(0L, store.currentJobId.value); assertFalse(store.appLockEnabled.value)
    }

    @Test
    fun confirmationPhraseAcceptsTheCapitalsShownInTheHeader() {
        assertTrue(com.worktracker.ui.confirmationMatches("DELETE DATA"))
        assertTrue(com.worktracker.ui.confirmationMatches("  delete data "))
        assertTrue(com.worktracker.ui.confirmationMatches("Delete Data"))
        assertFalse(com.worktracker.ui.confirmationMatches("DELETE"))
        assertFalse(com.worktracker.ui.confirmationMatches(""))
    }
}
