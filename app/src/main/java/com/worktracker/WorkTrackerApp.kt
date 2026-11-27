package com.worktracker

import android.app.Application
import com.worktracker.diag.CrashLogger

/** Installs the local-only crash logger as early as possible, before any activity or worker runs. */
class WorkTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (_: Throwable) { "?" }
        CrashLogger.install(this, version)
    }
}
