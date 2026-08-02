package com.worktracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.worktracker.data.BackupManager
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.Repository
import com.worktracker.notify.NotificationHelper
import com.worktracker.notify.ReminderScheduler
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repository.get(app)

    val jobs: StateFlow<List<Job>> =
        repo.jobs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allRecords: StateFlow<List<DayRecord>> =
        repo.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val currentJobId: StateFlow<Long> = repo.currentJobId

    val currentJob: StateFlow<Job?> =
        combine(jobs, currentJobId) { js, id -> js.firstOrNull { it.id == id } ?: js.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentSettings: StateFlow<PaySettings> =
        currentJob.map { it?.paySettings() ?: PaySettings() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PaySettings())
    val currentSchedule: StateFlow<WeeklySchedule> =
        currentJob.map { it?.schedule() ?: WeeklySchedule() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeeklySchedule())
    val recordsForCurrentJob: StateFlow<List<DayRecord>> =
        combine(allRecords, currentJobId) { rs, id -> rs.filter { it.jobId == id } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taxConfigSet: StateFlow<TaxConfigSet> = repo.settings.taxConfigSet
    val reminders: StateFlow<ReminderSettings> = repo.settings.reminders

    val onboarded: StateFlow<Boolean> = repo.settings.onboarded

    init { viewModelScope.launch { repo.ensureSeeded() } }

    fun completeOnboarding(hourlyRate: Double?, workStartEpochDay: Long) = viewModelScope.launch {
        repo.ensureSeeded()
        repo.currentJob()?.let { job ->
            repo.updateJob(job.copy(
                hourlyRate = hourlyRate ?: job.hourlyRate,
                workStartEpochDay = workStartEpochDay
            ))
        }
        repo.settings.setOnboarded()
    }

    // --- Jobs ---
    fun setCurrentJob(id: Long) = repo.setCurrentJob(id)
    fun addJob(name: String) = viewModelScope.launch { repo.setCurrentJob(repo.addJob(name)) }
    fun renameJob(id: Long, name: String) = viewModelScope.launch {
        repo.getJob(id)?.let { repo.updateJob(it.copy(name = name.ifBlank { it.name })) }
    }
    fun deleteJob(id: Long) = viewModelScope.launch { repo.deleteJob(id) }

    fun updateCurrentJobSettings(s: PaySettings) = viewModelScope.launch {
        val job = currentJob.value ?: return@launch
        repo.updateJob(Job.from(job.id, job.name, job.position, s, job.schedule()))
    }
    fun updateCurrentJobSchedule(sch: WeeklySchedule) = viewModelScope.launch {
        val job = currentJob.value ?: return@launch
        repo.updateJob(Job.from(job.id, job.name, job.position, job.paySettings(), sch))
    }

    // --- Records (current job) ---
    suspend fun getDay(epochDay: Long): DayRecord? = repo.getByDay(currentJobId.value, epochDay)
    fun upsert(record: DayRecord) = viewModelScope.launch { repo.upsert(record) }
    fun clearDay(epochDay: Long) = viewModelScope.launch { repo.deleteDay(currentJobId.value, epochDay) }

    // --- Global settings ---
    fun updateTaxConfig(c: TaxYearConfig) = repo.settings.updateTaxConfig(c)
    fun resetTaxConfig() = repo.settings.resetTaxConfigToDefaults()
    fun updateReminders(r: ReminderSettings) {
        repo.settings.updateReminders(r)
        ReminderScheduler.apply(getApplication(), r)
    }
    fun sendTestNotification() = NotificationHelper.notify(
        getApplication(), 1000, "Test reminder", "Notifications are working. You'll get reminders like this."
    )

    fun clearCurrentJobRecords() = viewModelScope.launch { repo.clearJobRecords(currentJobId.value) }
    fun clearAllData() = viewModelScope.launch { repo.clearAllData() }

    suspend fun buildBackupJson(): String = BackupManager.export(repo.snapshot())
    suspend fun restoreFromJson(json: String) = repo.restore(BackupManager.import(json))
}
