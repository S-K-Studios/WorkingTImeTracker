package com.worktracker.data

import android.content.Context
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.TaxYearConfig
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Single access point for jobs, day records and global settings. All local, no network. */
class Repository private constructor(
    private val db: AppDatabase,
    private val jobDao: JobDao,
    private val dao: DayRecordDao,
    val settings: SettingsStore
) {
    val jobs: Flow<List<Job>> = jobDao.observeAll()
    val records: Flow<List<DayRecord>> = dao.observeAll()
    val currentJobId: StateFlow<Long> = settings.currentJobId

    /** Ensure at least one job exists; seed the first job from the previous (legacy) settings. */
    suspend fun ensureSeeded() {
        if (jobDao.count() == 0) {
            val id = jobDao.insert(Job.from(0, "Job 1", 0, settings.legacyPaySettings(), settings.legacySchedule()))
            settings.setCurrentJobId(id)
        } else if (settings.currentJobId.value == 0L || jobDao.getById(settings.currentJobId.value) == null) {
            settings.setCurrentJobId(jobDao.getAllOnce().first().id)
        }
    }

    suspend fun addJob(name: String): Long {
        val pos = (jobDao.getAllOnce().maxOfOrNull { it.position } ?: -1) + 1
        return jobDao.insert(Job(name = name.ifBlank { "New job" }, position = pos))
    }

    suspend fun getJob(id: Long): Job? = jobDao.getById(id)
    suspend fun updateJob(job: Job) = jobDao.update(job)

    suspend fun deleteJob(id: Long) {
        val job = jobDao.getById(id) ?: return
        db.withTransaction {
            dao.deleteForJob(id)
            jobDao.delete(job)
        }
        if (settings.currentJobId.value == id) {
            settings.setCurrentJobId(jobDao.getAllOnce().firstOrNull()?.id ?: 0L)
        }
    }

    /** Re-insert a just-deleted job together with its records — backs "Undo" on delete job. */
    suspend fun restoreJob(job: Job, records: List<DayRecord>) {
        db.withTransaction {
            jobDao.insert(job)
            if (records.isNotEmpty()) dao.insertAll(records)
        }
    }

    fun setCurrentJob(id: Long) = settings.setCurrentJobId(id)

    suspend fun currentJob(): Job? =
        jobDao.getById(settings.currentJobId.value) ?: jobDao.getAllOnce().firstOrNull()
    suspend fun allJobsOnce(): List<Job> = jobDao.getAllOnce()
    suspend fun allRecordsOnce(): List<DayRecord> = dao.getAllOnce()

    suspend fun getByDay(jobId: Long, epochDay: Long): DayRecord? = dao.getByDay(jobId, epochDay)
    suspend fun upsert(record: DayRecord) = dao.upsert(record)
    suspend fun deleteDay(jobId: Long, epochDay: Long) = dao.deleteByDay(jobId, epochDay)

    /** Delete every job and day record (one transaction). Settings are cleared separately by [DataWiper]. */
    suspend fun clearAllData() {
        db.withTransaction {
            dao.clear()
            jobDao.clear()
            // Reset AUTOINCREMENT counters so a fresh start begins at job id 1 (table only exists once used).
            runCatching { db.openHelper.writableDatabase.execSQL("DELETE FROM sqlite_sequence") }
        }
    }

    /** The full "Delete all data" operation: database, settings, reminders, export files, widget. */
    fun wiper(context: Context, refreshWidget: suspend () -> Unit) = DataWiper(
        clearDatabase = { clearAllData() },
        clearSettings = { settings.clearAll() },
        cancelReminders = {
            val wm = androidx.work.WorkManager.getInstance(context.applicationContext)
            wm.cancelAllWork(); wm.pruneWork()
        },
        clearExportFiles = { DataWiper.deleteContents(java.io.File(context.applicationContext.cacheDir, "exports")) },
        clearDiagnostics = { DataWiper.deleteContents(java.io.File(context.applicationContext.filesDir, "diagnostics")) },
        clearOtherFiles = {
            val app = context.applicationContext
            DataWiper.deleteContents(app.cacheDir)
            app.externalCacheDir?.let { DataWiper.deleteContents(it) }
            DataWiper.deleteContents(java.io.File(app.filesDir, "datastore"))
        },
        dismissNotifications = {
            androidx.core.app.NotificationManagerCompat.from(context.applicationContext).cancelAll()
        },
        refreshWidget = refreshWidget
    )

    /** Wipe only one job's recorded days, keeping the job and its settings. */
    suspend fun clearJobRecords(jobId: Long) = dao.deleteForJob(jobId)

    suspend fun snapshot(): BackupManager.Snapshot = BackupManager.Snapshot(
        jobs = jobDao.getAllOnce(),
        records = dao.getAllOnce(),
        configSet = settings.taxConfigSet.value,
        reminders = settings.reminders.value
    )

    suspend fun restore(snapshot: BackupManager.Snapshot) {
        settings.updateTaxConfigSet(snapshot.configSet)
        settings.updateReminders(snapshot.reminders)
        db.withTransaction {
            dao.clear()
            jobDao.clear()
            jobDao.insertAll(snapshot.jobs)
            dao.insertAll(snapshot.records)
        }
        settings.setCurrentJobId(snapshot.jobs.firstOrNull()?.id ?: 0L)
    }

    companion object {
        @Volatile private var INSTANCE: Repository? = null

        fun get(context: Context): Repository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val db = AppDatabase.get(context)
                    Repository(db, db.jobDao(), db.dayRecordDao(), SettingsStore(context)).also { INSTANCE = it }
                }
            }
    }
}
