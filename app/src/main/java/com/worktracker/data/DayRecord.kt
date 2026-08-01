package com.worktracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RecordType { WORKED, ANNUAL_LEAVE, SICK, BANK_HOLIDAY, INDUCTION }

/**
 * What actually happened on a given day. One record per day, keyed by epoch-day
 * (LocalDate.toEpochDay). Days with no record are treated as either "to confirm"
 * (if the weekly schedule expects hours) or a rest day (if it does not).
 *
 * [hours] is decimal hours: worked hours for WORKED, or the day's paid hours for
 * ANNUAL_LEAVE / SICK (used to spread SSP and to value leave at the normal rate).
 * [confirmed] applies to WORKED days pre-filled from the schedule: false = still the
 * expected figure awaiting confirmation, true = the user has confirmed actual hours.
 */
@Entity(tableName = "day_records")
data class DayRecord(
    @PrimaryKey val epochDay: Long,
    val type: String,
    val hours: Double,
    val confirmed: Boolean,
    val note: String = "",
    val rateOverride: Double? = null
) {
    val recordType: RecordType get() = RecordType.valueOf(type)
}
