package com.worktracker.data

import android.content.Context
import android.content.SharedPreferences
import com.worktracker.pay.PayFrequency
import com.worktracker.pay.PaySettings
import com.worktracker.pay.PensionScheme
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.notify.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the user's pay settings and the (editable) tax-year rate config in SharedPreferences.
 * Exposes them as StateFlows so the UI reacts to changes. Fully local, no network.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _paySettings = MutableStateFlow(readPaySettings())
    val paySettings: StateFlow<PaySettings> = _paySettings.asStateFlow()

    private val _taxConfigSet = MutableStateFlow(ConfigJson.setFromString(prefs.getString(K_TY_SET, null)))
    val taxConfigSet: StateFlow<TaxConfigSet> = _taxConfigSet.asStateFlow()

    private val _schedule = MutableStateFlow(readSchedule())
    val schedule: StateFlow<WeeklySchedule> = _schedule.asStateFlow()

    private val _reminders = MutableStateFlow(readReminders())
    val reminders: StateFlow<ReminderSettings> = _reminders.asStateFlow()

    // Which job is currently selected (0 = none/All). Persisted.
    private val _currentJobId = MutableStateFlow(prefs.getLong(K_CURRENT_JOB, 0L))
    val currentJobId: StateFlow<Long> = _currentJobId.asStateFlow()

    private val _onboarded = MutableStateFlow(prefs.getBoolean(K_ONBOARDED, false))
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()
    fun setOnboarded() { prefs.edit().putBoolean(K_ONBOARDED, true).apply(); _onboarded.value = true }

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(K_APP_LOCK, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()
    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(K_APP_LOCK, enabled).apply()
        _appLockEnabled.value = enabled
    }

    fun setCurrentJobId(id: Long) {
        prefs.edit().putLong(K_CURRENT_JOB, id).apply()
        _currentJobId.value = id
    }

    /** Legacy single-job settings, used only to seed the first job on upgrade. */
    fun legacyPaySettings(): PaySettings = readPaySettings()
    fun legacySchedule(): WeeklySchedule = readSchedule()

    // --- Reminder settings ---

    private fun readReminders() = ReminderSettings(
        dailyConfirm = prefs.getBoolean(K_REM_DAILY, false),
        weeklyConfirm = prefs.getBoolean(K_REM_WEEKLY, false),
        leaveReminder = prefs.getBoolean(K_REM_LEAVE, false),
        reminderHour = prefs.getInt(K_REM_HOUR, 18),
        weeklyDayIndex = prefs.getInt(K_REM_WEEKDAY, 4)
    )

    fun updateReminders(r: ReminderSettings) {
        prefs.edit()
            .putBoolean(K_REM_DAILY, r.dailyConfirm)
            .putBoolean(K_REM_WEEKLY, r.weeklyConfirm)
            .putBoolean(K_REM_LEAVE, r.leaveReminder)
            .putInt(K_REM_HOUR, r.reminderHour)
            .putInt(K_REM_WEEKDAY, r.weeklyDayIndex)
            .apply()
        _reminders.value = r
    }

    // --- Weekly expected-hours schedule ---

    private fun readSchedule(): WeeklySchedule {
        val csv = prefs.getString(K_SCHEDULE, null) ?: return WeeklySchedule()
        val parts = csv.split(",").mapNotNull { it.toDoubleOrNull() }
        return if (parts.size == 7) WeeklySchedule(parts) else WeeklySchedule()
    }

    fun updateSchedule(s: WeeklySchedule) {
        prefs.edit().putString(K_SCHEDULE, s.hours.joinToString(",")).apply()
        _schedule.value = s
    }

    // --- Pay settings ---

    // Store decimals as strings so exact values round-trip (Float storage introduces noise).
    private fun getD(key: String, default: Double): Double =
        prefs.getString(key, null)?.toDoubleOrNull() ?: default

    private fun readPaySettings() = PaySettings(
        hourlyRate = getD(K_RATE, 12.21),
        // Pay periods are weekly throughout the app; the setting is fixed to weekly.
        payFrequency = PayFrequency.WEEKLY,
        taxCode = prefs.getString(K_CODE, "1257L") ?: "1257L",
        pensionScheme = PensionScheme.valueOf(
            prefs.getString(K_PEN_SCHEME, PensionScheme.NET_PAY_ARRANGEMENT.name)
                ?: PensionScheme.NET_PAY_ARRANGEMENT.name
        ),
        pensionPercent = getD(K_PEN_PCT, 5.0),
        overtimeMultiplier = getD(K_OT, 1.0),
        workStartEpochDay = prefs.getLong(K_WORK_START, 0L),
        leaveEntitlementDays = getD(K_LEAVE_DAYS, 28.0),
        leaveYearStartMonth = prefs.getInt(K_LEAVE_MONTH, 1),
        leaveYearStartDay = prefs.getInt(K_LEAVE_DAY, 1)
    )

    fun updatePaySettings(s: PaySettings) {
        prefs.edit()
            .putString(K_RATE, s.hourlyRate.toString())
            .putString(K_FREQ, s.payFrequency.name)
            .putString(K_CODE, s.taxCode)
            .putString(K_PEN_SCHEME, s.pensionScheme.name)
            .putString(K_PEN_PCT, s.pensionPercent.toString())
            .putString(K_OT, s.overtimeMultiplier.toString())
            .putLong(K_WORK_START, s.workStartEpochDay)
            .putString(K_LEAVE_DAYS, s.leaveEntitlementDays.toString())
            .putInt(K_LEAVE_MONTH, s.leaveYearStartMonth)
            .putInt(K_LEAVE_DAY, s.leaveYearStartDay)
            .apply()
        _paySettings.value = s
    }

    // --- Tax-year rate configs (multiple years, editable so they never go stale) ---

    private fun saveTaxConfigSet(set: TaxConfigSet) {
        prefs.edit().putString(K_TY_SET, ConfigJson.setToString(set)).apply()
        _taxConfigSet.value = set
    }

    /** Update (or add) the config for its tax year. */
    fun updateTaxConfig(c: TaxYearConfig) = saveTaxConfigSet(_taxConfigSet.value.withUpdated(c))

    fun updateTaxConfigSet(set: TaxConfigSet) = saveTaxConfigSet(set)

    fun resetTaxConfigToDefaults() = saveTaxConfigSet(TaxConfigSet.DEFAULT)

    private companion object {
        const val K_RATE = "hourly_rate"
        const val K_FREQ = "pay_frequency"
        const val K_CODE = "tax_code"
        const val K_PEN_SCHEME = "pension_scheme"
        const val K_PEN_PCT = "pension_percent"
        const val K_OT = "overtime_multiplier"
        const val K_WORK_START = "work_start_epoch_day"
        const val K_TY_SET = "tax_config_set_json"
        const val K_LEAVE_DAYS = "leave_days"
        const val K_LEAVE_MONTH = "leave_month"
        const val K_LEAVE_DAY = "leave_day"
        const val K_REM_DAILY = "rem_daily"
        const val K_REM_WEEKLY = "rem_weekly"
        const val K_REM_LEAVE = "rem_leave"
        const val K_REM_HOUR = "rem_hour"
        const val K_REM_WEEKDAY = "rem_weekday"
        const val K_CURRENT_JOB = "current_job_id"
        const val K_ONBOARDED = "onboarded"
        const val K_APP_LOCK = "app_lock_enabled"
        const val K_SCHEDULE = "weekly_schedule"
    }
}
