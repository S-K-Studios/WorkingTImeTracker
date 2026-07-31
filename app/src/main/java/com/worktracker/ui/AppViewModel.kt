package com.worktracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.worktracker.data.DayRecord
import com.worktracker.data.Repository
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repository.get(app)

    val records: StateFlow<List<DayRecord>> =
        repo.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paySettings: StateFlow<PaySettings> = repo.settings.paySettings
    val taxConfig: StateFlow<TaxYearConfig> = repo.settings.taxConfig
    val schedule: StateFlow<WeeklySchedule> = repo.settings.schedule
    val reminders: StateFlow<com.worktracker.notify.ReminderSettings> = repo.settings.reminders

    fun updateReminders(r: com.worktracker.notify.ReminderSettings) {
        repo.settings.updateReminders(r)
        com.worktracker.notify.ReminderScheduler.apply(getApplication(), r)
    }

    fun sendTestNotification() = com.worktracker.notify.NotificationHelper.notify(
        getApplication(), 1000, "Test reminder", "Notifications are working. You'll get reminders like this."
    )

    suspend fun getDay(epochDay: Long): DayRecord? = repo.getByDay(epochDay)

    fun upsert(record: DayRecord) = viewModelScope.launch { repo.upsert(record) }
    fun clearDay(epochDay: Long) = viewModelScope.launch { repo.deleteDay(epochDay) }

    suspend fun buildBackupJson(): String =
        com.worktracker.data.BackupManager.export(repo.snapshot())

    suspend fun restoreFromJson(json: String) =
        repo.restore(com.worktracker.data.BackupManager.import(json))

    fun updatePaySettings(s: PaySettings) = repo.settings.updatePaySettings(s)
    fun updateTaxConfig(c: TaxYearConfig) = repo.settings.updateTaxConfig(c)
    fun resetTaxConfig() = repo.settings.resetTaxConfigToDefaults()
    fun updateSchedule(s: WeeklySchedule) = repo.settings.updateSchedule(s)
}
