package com.worktracker.data

import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.TaxYearConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serialises everything the app holds (jobs + their records + global rate config + reminders)
 * to and from JSON, so a user can back up and restore. Pure string in/out — file IO is handled
 * by the caller via the Storage Access Framework.
 */
object BackupManager {
    const val VERSION = 2

    data class Snapshot(
        val jobs: List<Job>,
        val records: List<DayRecord>,
        val config: TaxYearConfig,
        val reminders: ReminderSettings
    )

    fun export(snapshot: Snapshot): String {
        val root = JSONObject()
        root.put("backupVersion", VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("jobs", JSONArray().apply {
            snapshot.jobs.forEach { j ->
                put(JSONObject().apply {
                    put("id", j.id); put("name", j.name); put("position", j.position)
                    put("hourlyRate", j.hourlyRate); put("taxCode", j.taxCode)
                    put("pensionScheme", j.pensionScheme); put("pensionPercent", j.pensionPercent)
                    put("overtimeMultiplier", j.overtimeMultiplier); put("workStartEpochDay", j.workStartEpochDay)
                    put("leaveEntitlementDays", j.leaveEntitlementDays)
                    put("leaveYearStartMonth", j.leaveYearStartMonth); put("leaveYearStartDay", j.leaveYearStartDay)
                    put("scheduleCsv", j.scheduleCsv)
                })
            }
        })

        root.put("records", JSONArray().apply {
            snapshot.records.forEach { r ->
                put(JSONObject().apply {
                    put("jobId", r.jobId); put("epochDay", r.epochDay); put("type", r.type)
                    put("hours", r.hours); put("confirmed", r.confirmed); put("note", r.note)
                    if (r.rateOverride != null) put("rateOverride", r.rateOverride)
                })
            }
        })

        val c = snapshot.config
        root.put("taxConfig", JSONObject().apply {
            put("taxYearLabel", c.taxYearLabel)
            put("personalAllowance", c.personalAllowance); put("basicRateLimit", c.basicRateLimit)
            put("additionalRateThreshold", c.additionalRateThreshold)
            put("basicRate", c.basicRate); put("higherRate", c.higherRate); put("additionalRate", c.additionalRate)
            put("allowanceTaperThreshold", c.allowanceTaperThreshold)
            put("niPrimaryThreshold", c.niPrimaryThreshold); put("niUpperEarningsLimit", c.niUpperEarningsLimit)
            put("niMainRate", c.niMainRate); put("niAdditionalRate", c.niAdditionalRate)
            put("sspWeeklyRate", c.sspWeeklyRate); put("sspPercentOfAwe", c.sspPercentOfAwe)
        })

        val rem = snapshot.reminders
        root.put("reminders", JSONObject().apply {
            put("dailyConfirm", rem.dailyConfirm); put("weeklyConfirm", rem.weeklyConfirm)
            put("leaveReminder", rem.leaveReminder); put("reminderHour", rem.reminderHour)
            put("weeklyDayIndex", rem.weeklyDayIndex)
        })
        return root.toString(2)
    }

    fun import(json: String): Snapshot {
        val root = JSONObject(json)

        val jobs = mutableListOf<Job>()
        root.optJSONArray("jobs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val d = Job()
                jobs.add(Job(
                    id = o.optLong("id", 0L),
                    name = o.optString("name", d.name),
                    position = o.optInt("position", i),
                    hourlyRate = o.optDouble("hourlyRate", d.hourlyRate),
                    taxCode = o.optString("taxCode", d.taxCode),
                    pensionScheme = o.optString("pensionScheme", d.pensionScheme),
                    pensionPercent = o.optDouble("pensionPercent", d.pensionPercent),
                    overtimeMultiplier = o.optDouble("overtimeMultiplier", d.overtimeMultiplier),
                    workStartEpochDay = o.optLong("workStartEpochDay", d.workStartEpochDay),
                    leaveEntitlementDays = o.optDouble("leaveEntitlementDays", d.leaveEntitlementDays),
                    leaveYearStartMonth = o.optInt("leaveYearStartMonth", d.leaveYearStartMonth),
                    leaveYearStartDay = o.optInt("leaveYearStartDay", d.leaveYearStartDay),
                    scheduleCsv = o.optString("scheduleCsv", d.scheduleCsv)
                ))
            }
        }

        val records = mutableListOf<DayRecord>()
        root.optJSONArray("records")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                records.add(DayRecord(
                    jobId = o.optLong("jobId", jobs.firstOrNull()?.id ?: 1L),
                    epochDay = o.getLong("epochDay"),
                    type = o.getString("type"),
                    hours = o.optDouble("hours", 0.0),
                    confirmed = o.optBoolean("confirmed", true),
                    note = o.optString("note", ""),
                    rateOverride = if (o.has("rateOverride")) o.optDouble("rateOverride") else null
                ))
            }
        }

        val dc = TaxYearConfig()
        val config = root.optJSONObject("taxConfig")?.let { o ->
            TaxYearConfig(
                taxYearLabel = o.optString("taxYearLabel", dc.taxYearLabel),
                personalAllowance = o.optDouble("personalAllowance", dc.personalAllowance),
                basicRateLimit = o.optDouble("basicRateLimit", dc.basicRateLimit),
                additionalRateThreshold = o.optDouble("additionalRateThreshold", dc.additionalRateThreshold),
                basicRate = o.optDouble("basicRate", dc.basicRate),
                higherRate = o.optDouble("higherRate", dc.higherRate),
                additionalRate = o.optDouble("additionalRate", dc.additionalRate),
                allowanceTaperThreshold = o.optDouble("allowanceTaperThreshold", dc.allowanceTaperThreshold),
                niPrimaryThreshold = o.optDouble("niPrimaryThreshold", dc.niPrimaryThreshold),
                niUpperEarningsLimit = o.optDouble("niUpperEarningsLimit", dc.niUpperEarningsLimit),
                niMainRate = o.optDouble("niMainRate", dc.niMainRate),
                niAdditionalRate = o.optDouble("niAdditionalRate", dc.niAdditionalRate),
                sspWeeklyRate = o.optDouble("sspWeeklyRate", dc.sspWeeklyRate),
                sspPercentOfAwe = o.optDouble("sspPercentOfAwe", dc.sspPercentOfAwe)
            )
        } ?: dc

        val dr = ReminderSettings()
        val reminders = root.optJSONObject("reminders")?.let { o ->
            ReminderSettings(
                dailyConfirm = o.optBoolean("dailyConfirm", dr.dailyConfirm),
                weeklyConfirm = o.optBoolean("weeklyConfirm", dr.weeklyConfirm),
                leaveReminder = o.optBoolean("leaveReminder", dr.leaveReminder),
                reminderHour = o.optInt("reminderHour", dr.reminderHour),
                weeklyDayIndex = o.optInt("weeklyDayIndex", dr.weeklyDayIndex)
            )
        } ?: dr

        return Snapshot(jobs, records, config, reminders)
    }
}
