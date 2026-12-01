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
                    scheduleCsv = o.optString("scheduleCsv", d.scheduleCsv),
                    rotationWeeks = o.optInt("rotationWeeks", d.rotationWeeks),
                    scheduleCsv2 = o.optString("scheduleCsv2", d.scheduleCsv2),
                    scheduleCsv3 = o.optString("scheduleCsv3", d.scheduleCsv3),
                    scheduleCsv4 = o.optString("scheduleCsv4", d.scheduleCsv4),
                    rotationAnchorEpochDay = o.optLong("rotationAnchorEpochDay", d.rotationAnchorEpochDay),
                    pensionBasis = o.optString("pensionBasis", d.pensionBasis),
                    studentLoanPlan = o.optString("studentLoanPlan", d.studentLoanPlan),
                    hasPostgradLoan = o.optBoolean("hasPostgradLoan", d.hasPostgradLoan),
                    ageBand = o.optString("ageBand", d.ageBand),
                    weekendMultiplier = o.optDouble("weekendMultiplier", d.weekendMultiplier),
                    bankHolidayMultiplier = o.optDouble("bankHolidayMultiplier", d.bankHolidayMultiplier),
                    taxBasis = o.optString("taxBasis", d.taxBasis),
                    bankHolidayNation = o.optString("bankHolidayNation", d.bankHolidayNation),
                    payslipFrequency = o.optString("payslipFrequency", d.payslipFrequency),
                    paydayValue = o.optInt("paydayValue", d.paydayValue).coerceIn(0, 31),
                    cutOffValue = o.optInt("cutOffValue", d.cutOffValue).coerceIn(0, 31),
                    sundayEnabled = o.optBoolean("sundayEnabled", d.sundayEnabled),
                    sundayMode = o.optString("sundayMode", d.sundayMode),
                    sundayRate = o.optDouble("sundayRate", d.sundayRate).let { if (it.isNaN() || it < 0) 0.0 else it },
                    nightEnabled = o.optBoolean("nightEnabled", d.nightEnabled),
                    nightMode = o.optString("nightMode", d.nightMode),
                    nightRate = o.optDouble("nightRate", d.nightRate).let { if (it.isNaN() || it < 0) 0.0 else it },
                    nightStartHour = o.optInt("nightStartHour", d.nightStartHour).coerceIn(0, 23),
                    nightEndHour = o.optInt("nightEndHour", d.nightEndHour).coerceIn(0, 23),
                    customAllowances = o.optString("customAllowances", d.customAllowances),
                    paydayRule = o.optString("paydayRule", d.paydayRule),
                    cutOffRule = o.optString("cutOffRule", d.cutOffRule),
                    cutOffDaysBefore = o.optInt("cutOffDaysBefore", d.cutOffDaysBefore).coerceIn(0, 60),
                    cycleAnchorEpochDay = o.optLong("cycleAnchorEpochDay", d.cycleAnchorEpochDay).coerceAtLeast(0L),
                    weekendAdjust = o.optBoolean("weekendAdjust", d.weekendAdjust),
                    jobTitle = o.optString("jobTitle", d.jobTitle),
                    company = o.optString("company", d.company),
                    bankHolidayRegion = o.optString("bankHolidayRegion", d.bankHolidayRegion),
                    paydaySkipBankHolidays = o.optBoolean("paydaySkipBankHolidays", d.paydaySkipBankHolidays),
                    showTakeHome = o.optBoolean("showTakeHome", d.showTakeHome),
                    employeeNiEnabled = o.optBoolean("employeeNiEnabled", d.employeeNiEnabled),
                    employeeNiRate = o.optDouble("employeeNiRate", d.employeeNiRate)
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
                val hours = o.optDouble("hours", 0.0).let { if (it.isNaN()) 0.0 else it.coerceIn(0.0, 24.0) }
                records.add(DayRecord(
                    jobId = o.optLong("jobId", jobs.firstOrNull()?.id ?: 1L),
                    epochDay = o.getLong("epochDay"),
                    type = type,
                    hours = hours,
                    confirmed = o.optBoolean("confirmed", true),
                    note = o.optString("note", ""),
                    rateOverride = if (o.has("rateOverride")) o.optDouble("rateOverride") else null,
                    breakMinutes = o.optInt("breakMinutes", 0).coerceIn(0, (hours * 60).toInt()),
                    nightShift = o.optBoolean("nightShift", false),
                    extraPay = o.optDouble("extraPay", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it.coerceAtMost(100000.0) },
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
