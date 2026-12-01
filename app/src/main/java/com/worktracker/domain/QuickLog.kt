package com.worktracker.domain

import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType

/**
 * Pure state transitions behind Home's "Log Today's Pattern", "+30m" and "+1h" actions, so the
 * rules are unit-testable without the UI. Every function returns the record to store (or null
 * when the action does not apply) and the caller keeps the previous record for Undo.
 */
object QuickLog {
    const val MAX_DAY_HOURS = 24.0

    /** Log today's scheduled shift as worked + confirmed, when it is scheduled and still pending. */
    fun patternRecord(jobId: Long, cell: DayCell): DayRecord? {
        if (cell.status != DayStatus.WORKED_PENDING || cell.expectedHours <= 0.0) return null
        return DayRecord(jobId, cell.epochDay, RecordType.WORKED.name, cell.expectedHours, confirmed = true)
    }

    /** Whether the +30m / +1h chips make sense for [cell] (not on leave, sick, bank holiday or induction days). */
    fun overtimeAvailable(cell: DayCell): Boolean {
        val r = cell.record ?: return true
        return r.recordType == RecordType.WORKED
    }

    /**
     * Add [minutes] of overtime to the day. An existing worked record gains the minutes; a
     * scheduled but unlogged day is logged as pattern + minutes; a rest day gets an ad-hoc
     * worked entry of just [minutes]. Hours are capped at [MAX_DAY_HOURS].
     */
    fun overtimeRecord(jobId: Long, cell: DayCell, minutes: Int): DayRecord? {
        if (minutes <= 0 || !overtimeAvailable(cell)) return null
        val extra = minutes / 60.0
        val existing = cell.record
        val base = existing?.hours ?: cell.expectedHours
        val hours = (base + extra).coerceAtMost(MAX_DAY_HOURS)
        return (existing ?: DayRecord(jobId, cell.epochDay, RecordType.WORKED.name, hours, confirmed = true))
            .copy(type = RecordType.WORKED.name, hours = hours, confirmed = true, startMinute = -1, finishMinute = -1) // hours changed: clock times no longer describe it
    }

    /** Hours the day will show after the change, used for the confirmation message. */
    fun hoursAfter(record: DayRecord): Double = record.hours
}
