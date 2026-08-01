package com.worktracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.WeeklySchedule

/**
 * A job. Each job carries its own pay settings and weekly schedule, and owns its own day records.
 * National figures (tax bands, NI, SSP) and reminders remain global, shared across all jobs.
 */
@Entity(tableName = "jobs")
data class Job(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "Job 1",
    val position: Int = 0,
    val hourlyRate: Double = 12.21,
    val taxCode: String = "1257L",
    val pensionScheme: String = PensionScheme.NET_PAY_ARRANGEMENT.name,
    val pensionPercent: Double = 5.0,
    val overtimeMultiplier: Double = 1.0,
    val workStartEpochDay: Long = 0L,
    val leaveEntitlementDays: Double = 28.0,
    val leaveYearStartMonth: Int = 1,
    val leaveYearStartDay: Int = 1,
    val scheduleCsv: String = "7.5,7.5,7.5,7.5,7.5,0.0,0.0"
) {
    fun paySettings(): PaySettings = PaySettings(
        hourlyRate = hourlyRate,
        payFrequency = PayFrequency.WEEKLY,
        taxCode = taxCode,
        pensionScheme = runCatching { PensionScheme.valueOf(pensionScheme) }.getOrDefault(PensionScheme.NET_PAY_ARRANGEMENT),
        pensionPercent = pensionPercent,
        overtimeMultiplier = overtimeMultiplier,
        workStartEpochDay = workStartEpochDay,
        leaveEntitlementDays = leaveEntitlementDays,
        leaveYearStartMonth = leaveYearStartMonth,
        leaveYearStartDay = leaveYearStartDay
    )

    fun schedule(): WeeklySchedule {
        val hours = scheduleCsv.split(",").mapNotNull { it.trim().toDoubleOrNull() }
        return if (hours.size == 7) WeeklySchedule(hours) else WeeklySchedule()
    }

    companion object {
        fun scheduleToCsv(schedule: WeeklySchedule) = schedule.hours.joinToString(",")

        /** Build a Job row from a name + settings + schedule. */
        fun from(id: Long, name: String, position: Int, settings: PaySettings, schedule: WeeklySchedule) = Job(
            id = id, name = name, position = position,
            hourlyRate = settings.hourlyRate,
            taxCode = settings.taxCode,
            pensionScheme = settings.pensionScheme.name,
            pensionPercent = settings.pensionPercent,
            overtimeMultiplier = settings.overtimeMultiplier,
            workStartEpochDay = settings.workStartEpochDay,
            leaveEntitlementDays = settings.leaveEntitlementDays,
            leaveYearStartMonth = settings.leaveYearStartMonth,
            leaveYearStartDay = settings.leaveYearStartDay,
            scheduleCsv = scheduleToCsv(schedule)
        )
    }
}
