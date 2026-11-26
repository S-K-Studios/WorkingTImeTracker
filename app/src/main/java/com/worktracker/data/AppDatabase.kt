package com.worktracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DayRecord::class, Job::class], version = 9, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayRecordDao(): DayRecordDao
    abstract fun jobDao(): JobDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        // Additive: adds the unpaid-break column, preserving existing records.
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_records ADD COLUMN breakMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Additive: adds up-to-4-week rotating rota support, preserving existing single-week schedules.
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN rotationWeeks INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE jobs ADD COLUMN scheduleCsv2 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE jobs ADD COLUMN scheduleCsv3 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE jobs ADD COLUMN scheduleCsv4 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE jobs ADD COLUMN rotationAnchorEpochDay INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Additive: pension basis, student loan plan/postgrad loan, and NMW age band per job.
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN pensionBasis TEXT NOT NULL DEFAULT 'GROSS'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN studentLoanPlan TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN hasPostgradLoan INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN ageBand TEXT NOT NULL DEFAULT 'AGE_21_PLUS'")
            }
        }

        // Additive: weekend and bank-holiday pay premium multipliers per job.
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN weekendMultiplier REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN bankHolidayMultiplier REAL NOT NULL DEFAULT 1.0")
            }
        }

        // Additive: opt-in cumulative Income Tax basis per job.
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN taxBasis TEXT NOT NULL DEFAULT 'PERIOD'")
            }
        }

        // Additive: optional nation for auto-detecting bank holidays actually worked (shift workers).
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN bankHolidayNation TEXT NOT NULL DEFAULT ''")
            }
        }

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "worktracker.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    // Pre-v3 schemas have no written migration; any other version gap fails loudly
                    // rather than silently wiping the user's records.
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build().also { INSTANCE = it }
            }
    }
}
