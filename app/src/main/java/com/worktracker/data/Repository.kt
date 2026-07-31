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
    suspend fun getBetween(fromInclusive: Long, toExclusive: Long): List<DayRecord> =
        dao.getBetween(fromInclusive, toExclusive)

    suspend fun upsert(record: DayRecord) = dao.upsert(record)
    suspend fun deleteDay(epochDay: Long) = dao.deleteByDay(epochDay)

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
