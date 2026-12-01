package com.worktracker.data

import androidx.room.Entity

enum class RecordType { WORKED, ANNUAL_LEAVE, SICK, BANK_HOLIDAY, INDUCTION }

/**
 * What actually happened on a given day for a given [jobId]. One record per (job, day),
 * keyed by epoch-day (LocalDate.toEpochDay). Days with no record are treated as either
 * "to confirm" (if the job's schedule expects hours) or a rest day (if it does not).
 *
 * [hours] is decimal hours: worked hours for WORKED, or the day's paid hours for
 * ANNUAL_LEAVE / BANK_HOLIDAY / INDUCTION (used to value the day at the normal rate).
 * [confirmed] applies to WORKED days pre-filled from the schedule.
 */
@Entity(tableName = "day_records", primaryKeys = ["jobId", "epochDay"])
data class DayRecord(
    val jobId: Long,
    val epochDay: Long,
    val type: String,
    val hours: Double,
    val confirmed: Boolean,
    val note: String = "",
    val rateOverride: Double? = null,
    /** Unpaid break in minutes (worked days). Paid hours = hours − break. */
    val breakMinutes: Int = 0,
    /** Flags a night shift so the job's night allowance applies. */
    val nightShift: Boolean = false,
    /** Ad-hoc extra pay in £ for this shift (on top of hours); 0 = none. */
    val extraPay: Double = 0.0,
    val extraLabel: String = "",
    /** Names of the job's custom allowances ticked on this shift (see AllowanceConfig.encodeNames). */
    val customAllowances: String = "",
    /** Shift start, minutes after midnight (0..1439); -1 = not recorded. */
    val startMinute: Int = -1,
    /** Shift finish, minutes after midnight (0..1439); -1 = not recorded. Earlier than start = overnight. */
    val finishMinute: Int = -1
) {
    /** True when both a start and a finish time were recorded. */
    val hasTimes: Boolean get() = startMinute in 0..1439 && finishMinute in 0..1439

    /** Paid hours after deducting the unpaid break (never below zero). */
    val paidHours: Double get() = (hours - breakMinutes / 60.0).coerceAtLeast(0.0)

    /** Falls back to WORKED for an unknown stored type instead of throwing on launch. */
    val recordType: RecordType get() = RecordType.entries.firstOrNull { it.name == type } ?: RecordType.WORKED
}
