package com.worktracker.data

import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.TaxConfigSet
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serialises everything the app holds (jobs + their records + global rate config + reminders)
 * to and from JSON, so a user can back up and restore. Pure string in/out — file IO is handled
 * by the caller via the Storage Access Framework.
 */
object BackupManager {
    const val VERSION = 2

    /** Plausible epoch-day window for a day record (1970 .. ~2243); anything else would break date maths. */
    val EPOCH_DAY_RANGE = 0L..100_000L

    /** A finite number within [min]..[max]; NaN / infinity / out-of-range values fall back to [default]. */
    internal fun JSONObject.finite(key: String, default: Double, min: Double, max: Double): Double {
        if (!has(key)) return default
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite() || v < min || v > max) default else v
    }

    data class Snapshot(
        val jobs: List<Job>,
        val records: List<DayRecord>,
        val configSet: TaxConfigSet,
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
                    put("rotationWeeks", j.rotationWeeks)
                    put("scheduleCsv2", j.scheduleCsv2); put("scheduleCsv3", j.scheduleCsv3); put("scheduleCsv4", j.scheduleCsv4)
                    put("rotationAnchorEpochDay", j.rotationAnchorEpochDay)
                    put("pensionBasis", j.pensionBasis); put("studentLoanPlan", j.studentLoanPlan)
                    put("hasPostgradLoan", j.hasPostgradLoan); put("ageBand", j.ageBand)
                    put("weekendMultiplier", j.weekendMultiplier); put("bankHolidayMultiplier", j.bankHolidayMultiplier)
                    put("taxBasis", j.taxBasis)
                    put("bankHolidayNation", j.bankHolidayNation)
                    put("payslipFrequency", j.payslipFrequency); put("paydayValue", j.paydayValue); put("cutOffValue", j.cutOffValue)
                    put("sundayEnabled", j.sundayEnabled); put("sundayMode", j.sundayMode); put("sundayRate", j.sundayRate)
                    put("nightEnabled", j.nightEnabled); put("nightMode", j.nightMode); put("nightRate", j.nightRate)
                    put("nightStartHour", j.nightStartHour); put("nightEndHour", j.nightEndHour)
                    put("customAllowances", j.customAllowances)
                    put("paydayRule", j.paydayRule); put("cutOffRule", j.cutOffRule); put("cutOffDaysBefore", j.cutOffDaysBefore)
                    put("cycleAnchorEpochDay", j.cycleAnchorEpochDay); put("weekendAdjust", j.weekendAdjust)
                    put("jobTitle", j.jobTitle); put("company", j.company)
                    put("bankHolidayRegion", j.bankHolidayRegion); put("paydaySkipBankHolidays", j.paydaySkipBankHolidays)
                    put("showTakeHome", j.showTakeHome); put("employeeNiEnabled", j.employeeNiEnabled); put("employeeNiRate", j.employeeNiRate)
                })
            }
        })

        root.put("records", JSONArray().apply {
            snapshot.records.forEach { r ->
                put(JSONObject().apply {
                    put("jobId", r.jobId); put("epochDay", r.epochDay); put("type", r.type)
                    put("hours", r.hours); put("confirmed", r.confirmed); put("note", r.note)
                    put("breakMinutes", r.breakMinutes)
                    put("startMinute", r.startMinute); put("finishMinute", r.finishMinute)
                    put("nightShift", r.nightShift); put("extraPay", r.extraPay)
                    put("extraLabel", r.extraLabel); put("customAllowances", r.customAllowances)
                    if (r.rateOverride != null) put("rateOverride", r.rateOverride)
                })
            }
        })

        root.put("taxConfigs", ConfigJson.setToJsonArray(snapshot.configSet))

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
                    id = o.optLong("id", 0L).takeIf { it > 0L } ?: (i + 1).toLong(),
                    name = o.optString("name", d.name),
                    position = o.optInt("position", i),
                    hourlyRate = o.finite("hourlyRate", d.hourlyRate, 0.0, 1_000.0),
                    taxCode = o.optString("taxCode", d.taxCode),
                    pensionScheme = o.optString("pensionScheme", d.pensionScheme),
                    pensionPercent = o.finite("pensionPercent", d.pensionPercent, 0.0, 100.0),
                    overtimeMultiplier = o.finite("overtimeMultiplier", d.overtimeMultiplier, 0.0, 10.0),
                    workStartEpochDay = o.optLong("workStartEpochDay", d.workStartEpochDay).coerceIn(EPOCH_DAY_RANGE),
                    leaveEntitlementDays = o.finite("leaveEntitlementDays", d.leaveEntitlementDays, 0.0, 366.0),
                    leaveYearStartMonth = o.optInt("leaveYearStartMonth", d.leaveYearStartMonth).coerceIn(1, 12),
                    leaveYearStartDay = o.optInt("leaveYearStartDay", d.leaveYearStartDay).coerceIn(1, 31),
                    scheduleCsv = o.optString("scheduleCsv", d.scheduleCsv),
                    rotationWeeks = o.optInt("rotationWeeks", d.rotationWeeks).coerceIn(1, 4),
                    scheduleCsv2 = o.optString("scheduleCsv2", d.scheduleCsv2),
                    scheduleCsv3 = o.optString("scheduleCsv3", d.scheduleCsv3),
                    scheduleCsv4 = o.optString("scheduleCsv4", d.scheduleCsv4),
                    rotationAnchorEpochDay = o.optLong("rotationAnchorEpochDay", d.rotationAnchorEpochDay).coerceIn(EPOCH_DAY_RANGE),
                    pensionBasis = o.optString("pensionBasis", d.pensionBasis),
                    studentLoanPlan = o.optString("studentLoanPlan", d.studentLoanPlan),
                    hasPostgradLoan = o.optBoolean("hasPostgradLoan", d.hasPostgradLoan),
                    ageBand = o.optString("ageBand", d.ageBand),
                    weekendMultiplier = o.finite("weekendMultiplier", d.weekendMultiplier, 0.0, 10.0),
                    bankHolidayMultiplier = o.finite("bankHolidayMultiplier", d.bankHolidayMultiplier, 0.0, 10.0),
                    taxBasis = o.optString("taxBasis", d.taxBasis),
                    bankHolidayNation = o.optString("bankHolidayNation", d.bankHolidayNation),
                    payslipFrequency = o.optString("payslipFrequency", d.payslipFrequency),
                    paydayValue = o.optInt("paydayValue", d.paydayValue).coerceIn(0, 31),
                    cutOffValue = o.optInt("cutOffValue", d.cutOffValue).coerceIn(0, 31),
                    sundayEnabled = o.optBoolean("sundayEnabled", d.sundayEnabled),
                    sundayMode = o.optString("sundayMode", d.sundayMode),
                    sundayRate = o.finite("sundayRate", d.sundayRate, 0.0, 1_000.0),
                    nightEnabled = o.optBoolean("nightEnabled", d.nightEnabled),
                    nightMode = o.optString("nightMode", d.nightMode),
                    nightRate = o.finite("nightRate", d.nightRate, 0.0, 1_000.0),
                    nightStartHour = o.optInt("nightStartHour", d.nightStartHour).coerceIn(0, 23),
                    nightEndHour = o.optInt("nightEndHour", d.nightEndHour).coerceIn(0, 23),
                    customAllowances = o.optString("customAllowances", d.customAllowances),
                    paydayRule = o.optString("paydayRule", d.paydayRule),
                    cutOffRule = o.optString("cutOffRule", d.cutOffRule),
                    cutOffDaysBefore = o.optInt("cutOffDaysBefore", d.cutOffDaysBefore).coerceIn(0, 60),
                    cycleAnchorEpochDay = o.optLong("cycleAnchorEpochDay", d.cycleAnchorEpochDay).coerceIn(EPOCH_DAY_RANGE),
                    weekendAdjust = o.optBoolean("weekendAdjust", d.weekendAdjust),
                    jobTitle = o.optString("jobTitle", d.jobTitle),
                    company = o.optString("company", d.company),
                    bankHolidayRegion = o.optString("bankHolidayRegion", d.bankHolidayRegion),
                    paydaySkipBankHolidays = o.optBoolean("paydaySkipBankHolidays", d.paydaySkipBankHolidays),
                    showTakeHome = o.optBoolean("showTakeHome", d.showTakeHome),
                    employeeNiEnabled = o.optBoolean("employeeNiEnabled", d.employeeNiEnabled),
                    employeeNiRate = o.finite("employeeNiRate", d.employeeNiRate, 0.0, 100.0)
                ))
            }
        }

        val records = mutableListOf<DayRecord>()
        root.optJSONArray("records")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                // An unknown type would make DayRecord.recordType throw on every later launch.
                val type = o.getString("type")
                if (RecordType.entries.none { it.name == type }) continue
                // A day outside a plausible range (or a record for a job that is not in the file) cannot be shown.
                val day = o.optLong("epochDay", Long.MIN_VALUE)
                if (day !in EPOCH_DAY_RANGE) continue
                val recordJob = o.optLong("jobId", jobs.firstOrNull()?.id ?: 1L)
                if (jobs.isNotEmpty() && jobs.none { it.id == recordJob }) continue
                val hours = o.optDouble("hours", 0.0).let { if (it.isNaN() || it.isInfinite()) 0.0 else it.coerceIn(0.0, 24.0) }
                records.add(DayRecord(
                    jobId = recordJob,
                    epochDay = day,
                    type = type,
                    hours = hours,
                    confirmed = o.optBoolean("confirmed", true),
                    note = o.optString("note", ""),
                    rateOverride = o.finite("rateOverride", -1.0, 0.0, 1_000.0).takeIf { it > 0.0 },
                    breakMinutes = o.optInt("breakMinutes", 0).coerceIn(0, (hours * 60).toInt()),
                    nightShift = o.optBoolean("nightShift", false),
                    extraPay = o.finite("extraPay", 0.0, 0.0, 100_000.0),
                    extraLabel = o.optString("extraLabel", ""),
                    customAllowances = o.optString("customAllowances", ""),
                    startMinute = o.optInt("startMinute", -1).takeIf { it in 0..1439 } ?: -1,
                    finishMinute = o.optInt("finishMinute", -1).takeIf { it in 0..1439 } ?: -1
                ))
            }
        }

        val configSet = root.optJSONArray("taxConfigs")?.let { ConfigJson.setFromJsonArray(it) } ?: TaxConfigSet.DEFAULT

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

        return Snapshot(jobs, records, configSet, reminders)
    }
}
