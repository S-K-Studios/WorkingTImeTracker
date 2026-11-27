package com.worktracker.data

import java.io.File

/**
 * "Delete all data", end to end. Every step runs even if an earlier one fails, so a single
 * failure can't leave half the data behind; the result lists what failed so the UI can say so.
 *
 * Order matters: the database goes first, settings (which flips the onboarding flag and so routes
 * the UI back to setup) go last.
 */
class DataWiper(
    private val clearDatabase: suspend () -> Unit,
    private val clearSettings: () -> Unit,
    private val cancelReminders: () -> Unit,
    private val clearExportFiles: () -> Unit,
    private val refreshWidget: suspend () -> Unit
) {
    data class Result(val failedSteps: List<String>) {
        val success: Boolean get() = failedSteps.isEmpty()
    }

    suspend fun wipe(onError: (String, Throwable) -> Unit = { _, _ -> }): Result {
        val failed = mutableListOf<String>()
        suspend fun step(name: String, block: suspend () -> Unit) {
            try { block() } catch (t: Throwable) { failed += name; onError(name, t) }
        }
        step("reminders") { cancelReminders() }
        step("database") { clearDatabase() }
        step("export files") { clearExportFiles() }
        step("settings") { clearSettings() }
        step("widget") { refreshWidget() }
        return Result(failed)
    }

    companion object {
        /** Delete everything inside [dir] (shared CSV/Excel/log exports), keeping the directory. */
        fun deleteContents(dir: File) {
            if (!dir.exists()) return
            dir.listFiles()?.forEach { if (!it.deleteRecursively()) throw java.io.IOException("could not delete ${it.name}") }
        }
    }
}
