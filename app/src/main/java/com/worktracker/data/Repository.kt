package com.worktracker.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Single access point for day records and settings. All local, no network. */
class Repository private constructor(
    private val dao: DayRecordDao,
    val settings: SettingsStore
) {
    val records: Flow<List<DayRecord>> = dao.observeAll()

    suspend fun getByDay(epochDay: Long): DayRecord? = dao.getByDay(epochDay)
    suspend fun getAllOnce(): List<DayRecord> = dao.getAllOnce()
    suspend fun getBetween(fromInclusive: Long, toExclusive: Long): List<DayRecord> =
        dao.getBetween(fromInclusive, toExclusive)

    suspend fun upsert(record: DayRecord) = dao.upsert(record)
    suspend fun deleteDay(epochDay: Long) = dao.deleteByDay(epochDay)

    /** Gather everything for a backup. */
    suspend fun snapshot(): BackupManager.Snapshot = BackupManager.Snapshot(
        records = dao.getAllOnce(),
        settings = settings.paySettings.value,
        config = settings.taxConfig.value,
        schedule = settings.schedule.value
    )

    /** Replace all data with a restored backup. */
    suspend fun restore(snapshot: BackupManager.Snapshot) {
        settings.updatePaySettings(snapshot.settings)
        settings.updateTaxConfig(snapshot.config)
        settings.updateSchedule(snapshot.schedule)
        dao.clear()
        dao.insertAll(snapshot.records)
    }

    companion object {
        @Volatile private var INSTANCE: Repository? = null

        fun get(context: Context): Repository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Repository(
                    dao = AppDatabase.get(context).dayRecordDao(),
                    settings = SettingsStore(context)
                ).also { INSTANCE = it }
            }
    }
}
