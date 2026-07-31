package com.worktracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DayRecord::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayRecordDao(): DayRecordDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "worktracker.db"
                )
                    // v2 is the baseline. Future schema changes must add a Migration here so
                    // user data is preserved (no destructive fallback). JSON backup/restore in
                    // Settings is the user-facing safety net on top of this.
                    // .addMigrations(MIGRATION_2_3, ...)
                    .build().also { INSTANCE = it }
            }
    }
}
