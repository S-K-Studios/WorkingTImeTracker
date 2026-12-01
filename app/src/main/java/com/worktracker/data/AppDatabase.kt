package com.worktracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DayRecord::class, Job::class], version = 13, exportSchema = true)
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

        // Additive: payslip cadence/payday/cut-off, Sunday/night/custom allowances, and per-shift extras.
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN payslipFrequency TEXT NOT NULL DEFAULT 'WEEKLY'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN paydayValue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN cutOffValue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN sundayEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN sundayMode TEXT NOT NULL DEFAULT 'PER_HOUR'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN sundayRate REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN nightEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN nightMode TEXT NOT NULL DEFAULT 'PER_HOUR'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN nightRate REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN nightStartHour INTEGER NOT NULL DEFAULT 22")
                db.execSQL("ALTER TABLE jobs ADD COLUMN nightEndHour INTEGER NOT NULL DEFAULT 6")
                db.execSQL("ALTER TABLE jobs ADD COLUMN customAllowances TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE day_records ADD COLUMN nightShift INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE day_records ADD COLUMN extraPay REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE day_records ADD COLUMN extraLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE day_records ADD COLUMN customAllowances TEXT NOT NULL DEFAULT ''")
            }
        }

        // Additive: job title + company, payday rule, cut-off rule/offset, pay-cycle anchor, weekend adjust.
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN paydayRule TEXT NOT NULL DEFAULT 'FIXED_DAY'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN cutOffRule TEXT NOT NULL DEFAULT 'FIXED_DATE'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN cutOffDaysBefore INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN cycleAnchorEpochDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE jobs ADD COLUMN weekendAdjust INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE jobs ADD COLUMN jobTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE jobs ADD COLUMN company TEXT NOT NULL DEFAULT ''")
            }
        }

        // Additive: bank-holiday region + payday shifting, optional take-home / employee NI settings.
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jobs ADD COLUMN bankHolidayRegion TEXT NOT NULL DEFAULT 'ENGLAND_WALES'")
                db.execSQL("ALTER TABLE jobs ADD COLUMN paydaySkipBankHolidays INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE jobs ADD COLUMN showTakeHome INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE jobs ADD COLUMN employeeNiEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE jobs ADD COLUMN employeeNiRate REAL NOT NULL DEFAULT 0")
            }
        }

        // Additive: optional shift start / finish times (minutes after midnight, -1 = not recorded).
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_records ADD COLUMN startMinute INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE day_records ADD COLUMN finishMinute INTEGER NOT NULL DEFAULT -1")
            }
        }

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "worktracker.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13)
                    // Pre-v3 schemas have no written migration; any other version gap fails loudly
                    // rather than silently wiping the user's records.
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build().also { INSTANCE = it }
            }
    }
}
