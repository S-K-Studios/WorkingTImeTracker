package com.worktracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DayRecordDao {

    /** All records across every job; callers filter/group by jobId. */
    @Query("SELECT * FROM day_records ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<DayRecord>>

    @Query("SELECT * FROM day_records")
    suspend fun getAllOnce(): List<DayRecord>

    @Query("SELECT * FROM day_records WHERE jobId = :jobId AND epochDay = :epochDay")
    suspend fun getByDay(jobId: Long, epochDay: Long): DayRecord?

    @Upsert
    suspend fun upsert(record: DayRecord)

    @Delete
    suspend fun delete(record: DayRecord)

    @Query("DELETE FROM day_records WHERE jobId = :jobId AND epochDay = :epochDay")
    suspend fun deleteByDay(jobId: Long, epochDay: Long)

    @Query("DELETE FROM day_records WHERE jobId = :jobId")
    suspend fun deleteForJob(jobId: Long)

    @Query("DELETE FROM day_records")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<DayRecord>)
}
