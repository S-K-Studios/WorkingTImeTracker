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
class SettingsStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    )

    /**
     * Erase every stored setting — including the onboarding flag, current job, app lock, reminders,
     * tax rates and the legacy single-job values — and reset all in-memory state to first-run
     * defaults. The onboarding flag flips last so the UI only routes back to setup once the rest is clean.
     */
    fun clearAll() {
        prefs.edit().clear().commit()
        _taxConfigSet.value = TaxConfigSet.DEFAULT
        _reminders.value = ReminderSettings()
        _currentJobId.value = 0L
        _appLockEnabled.value = false
        _onboarded.value = false
    }

    private val _taxConfigSet = MutableStateFlow(ConfigJson.setFromString(safeString(K_TY_SET)))
    val taxConfigSet: StateFlow<TaxConfigSet> = _taxConfigSet.asStateFlow()

    private val _reminders = MutableStateFlow(readReminders())
    val reminders: StateFlow<ReminderSettings> = _reminders.asStateFlow()

    // Which job is currently selected (0 = none/All). Persisted.
    private val _currentJobId = MutableStateFlow(safeLong(K_CURRENT_JOB, 0L))
    val currentJobId: StateFlow<Long> = _currentJobId.asStateFlow()

    private val _onboarded = MutableStateFlow(safeBool(K_ONBOARDED, false))
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()
    fun setOnboarded() { prefs.edit().putBoolean(K_ONBOARDED, true).apply(); _onboarded.value = true }

    private val _appLockEnabled = MutableStateFlow(safeBool(K_APP_LOCK, false))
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

    private fun readReminders(): ReminderSettings = try {
        ReminderSettings(
            dailyConfirm = prefs.getBoolean(K_REM_DAILY, false),
            weeklyConfirm = prefs.getBoolean(K_REM_WEEKLY, false),
            leaveReminder = prefs.getBoolean(K_REM_LEAVE, false),
            reminderHour = prefs.getInt(K_REM_HOUR, 18).coerceIn(0, 23),
            weeklyDayIndex = prefs.getInt(K_REM_WEEKDAY, 4).coerceIn(0, 6)
        )
    } catch (_: Throwable) { ReminderSettings() } // legacy/partial prefs of the wrong type

    private fun safeLong(key: String, default: Long): Long = try { prefs.getLong(key, default) } catch (_: Throwable) { default }
    private fun safeBool(key: String, default: Boolean): Boolean = try { prefs.getBoolean(key, default) } catch (_: Throwable) { default }
    private fun safeString(key: String): String? = try { prefs.getString(key, null) } catch (_: Throwable) { null }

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

    // --- Pay settings ---

    // Store decimals as strings so exact values round-trip (Float storage introduces noise).
    private fun getD(key: String, default: Double): Double =
        prefs.getString(key, null)?.toDoubleOrNull() ?: default

    private fun readPaySettings() = PaySettings(
        hourlyRate = getD(K_RATE, 12.21),
        // Pay periods are weekly throughout the app; the setting is fixed to weekly.
        payFrequency = PayFrequency.WEEKLY,
        taxCode = prefs.getString(K_CODE, "1257L") ?: "1257L",
        pensionScheme = runCatching { PensionScheme.valueOf(
            prefs.getString(K_PEN_SCHEME, PensionScheme.NET_PAY_ARRANGEMENT.name)
                ?: PensionScheme.NET_PAY_ARRANGEMENT.name
        ) }.getOrDefault(PensionScheme.NET_PAY_ARRANGEMENT),
        pensionPercent = getD(K_PEN_PCT, 5.0),
        overtimeMultiplier = getD(K_OT, 1.0),
        workStartEpochDay = prefs.getLong(K_WORK_START, 0L),
        leaveEntitlementDays = getD(K_LEAVE_DAYS, 28.0),
        leaveYearStartMonth = prefs.getInt(K_LEAVE_MONTH, 1),
        leaveYearStartDay = prefs.getInt(K_LEAVE_DAY, 1)
    )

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
