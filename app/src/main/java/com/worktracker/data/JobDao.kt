package com.worktracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {

    @Query("SELECT * FROM jobs ORDER BY position ASC, id ASC")
    fun observeAll(): Flow<List<Job>>

    @Query("SELECT * FROM jobs ORDER BY position ASC, id ASC")
    suspend fun getAllOnce(): List<Job>

    @Query("SELECT COUNT(*) FROM jobs")
    suspend fun count(): Int

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun getById(id: Long): Job?

    // REPLACE so restoring a just-deleted job (with its original, explicit id) after an
    // "Undo" always succeeds even if the row briefly existed and was removed.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: Job): Long

    @Update
    suspend fun update(job: Job)

    @Delete
    suspend fun delete(job: Job)

    @Query("DELETE FROM jobs")
    suspend fun clear()

    @Insert
    suspend fun insertAll(jobs: List<Job>)
}
