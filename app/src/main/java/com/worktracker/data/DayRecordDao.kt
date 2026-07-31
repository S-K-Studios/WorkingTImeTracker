package com.worktracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DayRecordDao {

    @Query("SELECT * FROM day_records ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<DayRecord>>

    @Query("SELECT * FROM day_records WHERE epochDay >= :fromInclusive AND epochDay < :toExclusive ORDER BY epochDay ASC")
    suspend fun getBetween(fromInclusive: Long, toExclusive: Long): List<DayRecord>

    @Query("SELECT * FROM day_records WHERE epochDay = :epochDay")
    suspend fun getByDay(epochDay: Long): DayRecord?

    @Upsert
    suspend fun upsert(record: DayRecord)

    @Delete
    suspend fun delete(record: DayRecord)

    @Query("DELETE FROM day_records WHERE epochDay = :epochDay")
    suspend fun deleteByDay(epochDay: Long)
}
