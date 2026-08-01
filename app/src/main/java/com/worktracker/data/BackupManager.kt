package com.worktracker.data

import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serialises everything the app holds (records + settings + rate config + schedule) to and from
 * JSON, so a user can back up and restore their data. Pure string in/out — file IO is handled by
 * the caller via the Storage Access Framework.
 */
object BackupManager {
    const val VERSION = 1

    data class Snapshot(
        val records: List<DayRecord>,
        val settings: PaySettings,
        val config: TaxYearConfig,
        val schedule: WeeklySchedule
    )

    fun export(snapshot: Snapshot): String {
        val root = JSONObject()
        root.put("backupVersion", VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val s = snapshot.settings
        root.put("settings", JSONObject().apply {
            put("hourlyRate", s.hourlyRate)
            put("taxCode", s.taxCode)
            put("pensionScheme", s.pensionScheme.name)
            put("pensionPercent", s.pensionPercent)
            put("overtimeMultiplier", s.overtimeMultiplier)
            put("workStartEpochDay", s.workStartEpochDay)
            put("leaveEntitlementDays", s.leaveEntitlementDays)
            put("leaveYearStartMonth", s.leaveYearStartMonth)
            put("leaveYearStartDay", s.leaveYearStartDay)
        })

        val c = snapshot.config
        root.put("taxConfig", JSONObject().apply {
            put("taxYearLabel", c.taxYearLabel)
            put("personalAllowance", c.personalAllowance)
            put("basicRateLimit", c.basicRateLimit)
            put("additionalRateThreshold", c.additionalRateThreshold)
            put("basicRate", c.basicRate)
            put("higherRate", c.higherRate)
            put("additionalRate", c.additionalRate)
            put("allowanceTaperThreshold", c.allowanceTaperThreshold)
            put("niPrimaryThreshold", c.niPrimaryThreshold)
            put("niUpperEarningsLimit", c.niUpperEarningsLimit)
            put("niMainRate", c.niMainRate)
            put("niAdditionalRate", c.niAdditionalRate)
            put("sspWeeklyRate", c.sspWeeklyRate)
            put("sspPercentOfAwe", c.sspPercentOfAwe)
        })

        root.put("schedule", JSONArray(snapshot.schedule.hours))

        root.put("records", JSONArray().apply {
            snapshot.records.forEach { r ->
                put(JSONObject().apply {
                    put("epochDay", r.epochDay)
                    put("type", r.type)
                    put("hours", r.hours)
                    put("confirmed", r.confirmed)
                    put("note", r.note)
                    if (r.rateOverride != null) put("rateOverride", r.rateOverride)
                })
            }
        })
        return root.toString(2)
    }

    /** Parses a backup. Missing fields fall back to defaults so partial/old files still load. */
    fun import(json: String): Snapshot {
        val root = JSONObject(json)
        val d = PaySettings()
        val settings = root.optJSONObject("settings")?.let { o ->
            PaySettings(
                hourlyRate = o.optDouble("hourlyRate", d.hourlyRate),
                payFrequency = PayFrequency.WEEKLY,
                taxCode = o.optString("taxCode", d.taxCode),
                pensionScheme = runCatching { PensionScheme.valueOf(o.optString("pensionScheme", d.pensionScheme.name)) }
                    .getOrDefault(d.pensionScheme),
                pensionPercent = o.optDouble("pensionPercent", d.pensionPercent),
                overtimeMultiplier = o.optDouble("overtimeMultiplier", d.overtimeMultiplier),
                workStartEpochDay = o.optLong("workStartEpochDay", d.workStartEpochDay),
                leaveEntitlementDays = o.optDouble("leaveEntitlementDays", d.leaveEntitlementDays),
                leaveYearStartMonth = o.optInt("leaveYearStartMonth", d.leaveYearStartMonth),
                leaveYearStartDay = o.optInt("leaveYearStartDay", d.leaveYearStartDay)
            )
        } ?: d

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

        val schedule = root.optJSONArray("schedule")?.let { arr ->
            val hours = (0 until arr.length()).map { arr.optDouble(it, 0.0) }
            if (hours.size == 7) WeeklySchedule(hours) else WeeklySchedule()
        } ?: WeeklySchedule()

        val records = mutableListOf<DayRecord>()
        root.optJSONArray("records")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                records.add(
                    DayRecord(
                        epochDay = o.getLong("epochDay"),
                        type = o.getString("type"),
                        hours = o.optDouble("hours", 0.0),
                        confirmed = o.optBoolean("confirmed", true),
                        note = o.optString("note", ""),
                        rateOverride = if (o.has("rateOverride")) o.optDouble("rateOverride") else null
                    )
                )
            }
        }
        return Snapshot(records, settings, config, schedule)
    }
}
