package com.worktracker.diag

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local, rotating crash / error log. 100% offline: written to app-private storage, never sent
 * anywhere. Capped at [MAX_BYTES]; the oldest entries are dropped first. Only the exception class,
 * a truncated message and the stack trace are stored — never user notes or other personal text.
 */
class CrashLogger(private val dir: File, private val appVersion: String, private val deviceInfo: String) {

    data class Entry(
        val time: Long, val fatal: Boolean, val screen: String, val thread: String,
        val appVersion: String, val device: String, val type: String, val message: String, val stack: String
    ) {
        fun format(): String = buildString {
            append(stamp(time)).append(if (fatal) "  FATAL" else "  ERROR").append('\n')
            append("App ").append(appVersion).append("  |  ").append(device).append('\n')
            append("Screen: ").append(screen).append("  |  Thread: ").append(thread).append('\n')
            append(type)
            if (message.isNotBlank()) append(": ").append(message)
            append('\n').append(stack)
        }
    }

    private val logFile get() = File(dir, LOG_NAME)
    private val flagFile get() = File(dir, UNSEEN_NAME)

    @Synchronized
    fun record(t: Throwable, fatal: Boolean, screen: String = currentScreen, thread: String = Thread.currentThread().name) {
        try {
            val entry = Entry(
                System.currentTimeMillis(), fatal, screen, thread, appVersion, deviceInfo,
                t.javaClass.name, (t.message ?: "").take(MAX_MESSAGE),
                t.stackTraceToString().take(MAX_STACK)
            )
            val all = (readEntries() + entry).toMutableList()
            var json = toJson(all)
            while (json.toByteArray().size > MAX_BYTES && all.size > 1) {
                all.removeAt(0)
                json = toJson(all)
            }
            // A single entry larger than the cap is truncated rather than kept whole.
            if (json.toByteArray().size > MAX_BYTES) json = json.take(MAX_BYTES)
            dir.mkdirs()
            logFile.writeText(json)
            if (fatal) flagFile.writeText("1")
        } catch (_: Throwable) {
            // The logger must never be the thing that crashes the app.
        }
    }

    @Synchronized
    fun readEntries(): List<Entry> = try {
        if (!logFile.exists()) emptyList() else {
            val arr = JSONArray(logFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Entry(
                    o.optLong("t"), o.optBoolean("fatal"), o.optString("screen"), o.optString("thread"),
                    o.optString("v"), o.optString("device"), o.optString("type"), o.optString("msg"), o.optString("stack")
                )
            }
        }
    } catch (_: Throwable) { emptyList() }

    /** The full report as plain text, newest first — what Copy and Export use. */
    fun report(): String {
        val entries = readEntries().reversed()
        if (entries.isEmpty()) return "No crash or error entries recorded."
        return "WorkTimeTracker diagnostics — $appVersion\n\n" + entries.joinToString("\n\n----------\n\n") { it.format() }
    }

    fun sizeBytes(): Long = if (logFile.exists()) logFile.length() else 0L

    /** True when the previous session recorded an uncaught crash the user hasn't dismissed. */
    fun hasUnseenCrash(): Boolean = flagFile.exists()
    fun markSeen() { try { flagFile.delete() } catch (_: Throwable) {} }

    @Synchronized
    fun clear() {
        try { logFile.delete(); flagFile.delete() } catch (_: Throwable) {}
    }

    /** Write the report to a shareable file in [dir] and return it. */
    fun exportFile(): File = File(dir, "WorkTimeTracker-crash-log.txt").also { it.writeText(report()) }

    private fun toJson(list: List<Entry>): String = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("t", e.time); put("fatal", e.fatal); put("screen", e.screen); put("thread", e.thread)
                put("v", e.appVersion); put("device", e.device); put("type", e.type)
                put("msg", e.message); put("stack", e.stack)
            })
        }
    }.toString()

    companion object {
        const val MAX_BYTES = 200 * 1024
        private const val MAX_MESSAGE = 300
        private const val MAX_STACK = 6000
        const val LOG_NAME = "crash_logs.json"
        private const val UNSEEN_NAME = "crash_unseen.flag"

        /** Route / setup step the user was on; updated by the UI so crashes are attributable. */
        @Volatile var currentScreen: String = "launch"

        @Volatile private var instance: CrashLogger? = null
        fun get(): CrashLogger? = instance

        fun stamp(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.UK).format(Date(t))

        /** Create the logger and install the default uncaught-exception handler (chains to the previous one). */
        fun install(context: Context, appVersion: String): CrashLogger {
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
            val logger = CrashLogger(File(context.applicationContext.filesDir, "diagnostics"), appVersion, device)
            instance = logger
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, e ->
                logger.record(e, fatal = true, thread = thread.name)
                previous?.uncaughtException(thread, e)
            }
            return logger
        }
    }
}
