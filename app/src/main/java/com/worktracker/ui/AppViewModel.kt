package com.worktracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.worktracker.data.BackupManager
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.Repository
import com.worktracker.domain.Rota
import com.worktracker.notify.NotificationHelper
import com.worktracker.notify.ReminderScheduler
import com.worktracker.notify.ReminderSettings
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxConfigSet
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import com.worktracker.widget.WorkTrackerWidget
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
    val currentRota: StateFlow<Rota> =
        currentJob.map { it?.rota() ?: Rota.single(WeeklySchedule()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Rota.single(WeeklySchedule()))
    val recordsForCurrentJob: StateFlow<List<DayRecord>> =
        combine(allRecords, currentJobId) { rs, id -> rs.filter { it.jobId == id } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taxConfigSet: StateFlow<TaxConfigSet> = repo.settings.taxConfigSet
    val reminders: StateFlow<ReminderSettings> = repo.settings.reminders

    val onboarded: StateFlow<Boolean> = repo.settings.onboarded
    val appLockEnabled: StateFlow<Boolean> = repo.settings.appLockEnabled
    fun setAppLockEnabled(enabled: Boolean) = repo.settings.setAppLockEnabled(enabled)

    init { viewModelScope.launch { repo.ensureSeeded() } }

    private suspend fun refreshWidget() = WorkTrackerWidget.refresh(getApplication())

    fun completeOnboarding(
        hourlyRate: Double?,
        workStartEpochDay: Long,
        weeks: List<WeeklySchedule>,
        anchorEpochDay: Long,
        leaveEntitlementDays: Double?
    ) = viewModelScope.launch {
        repo.ensureSeeded()
        repo.currentJob()?.let { job ->
            repo.updateJob(job.copy(
                hourlyRate = hourlyRate ?: job.hourlyRate,
                workStartEpochDay = workStartEpochDay,
                leaveEntitlementDays = leaveEntitlementDays ?: job.leaveEntitlementDays,
                scheduleCsv = weeks.getOrNull(0)?.let(Job.Companion::scheduleToCsv) ?: job.scheduleCsv,
                scheduleCsv2 = weeks.getOrNull(1)?.let(Job.Companion::scheduleToCsv) ?: "",
                scheduleCsv3 = weeks.getOrNull(2)?.let(Job.Companion::scheduleToCsv) ?: "",
                scheduleCsv4 = weeks.getOrNull(3)?.let(Job.Companion::scheduleToCsv) ?: "",
                rotationWeeks = weeks.size.coerceIn(1, 4),
                rotationAnchorEpochDay = anchorEpochDay
            ))
        }
        repo.settings.setOnboarded()
        refreshWidget()
    }

    // --- Jobs ---
    fun setCurrentJob(id: Long) { repo.setCurrentJob(id); viewModelScope.launch { refreshWidget() } }
    fun addJob(name: String) = viewModelScope.launch { repo.setCurrentJob(repo.addJob(name)); refreshWidget() }
    fun renameJob(id: Long, name: String) = viewModelScope.launch {
        repo.getJob(id)?.let { repo.updateJob(it.copy(name = name.ifBlank { it.name })) }
        refreshWidget()
    }
    fun deleteJob(id: Long) = viewModelScope.launch { repo.deleteJob(id); refreshWidget() }
    /** Re-insert a just-deleted job with its records — backs the "Undo" action on delete job. */
    fun restoreJob(job: Job, records: List<DayRecord>) = viewModelScope.launch {
        repo.restoreJob(job, records)
        setCurrentJob(job.id)
        refreshWidget()
    }

    fun updateCurrentJobSettings(s: PaySettings) = viewModelScope.launch {
        val job = currentJob.value ?: return@launch
        repo.updateJob(Job.from(job.id, job.name, job.position, s, job.schedule()).copy(
            scheduleCsv2 = job.scheduleCsv2, scheduleCsv3 = job.scheduleCsv3, scheduleCsv4 = job.scheduleCsv4,
            rotationWeeks = job.rotationWeeks, rotationAnchorEpochDay = job.rotationAnchorEpochDay
        ))
        refreshWidget()
    }
    fun updateCurrentJobSchedule(sch: WeeklySchedule) = viewModelScope.launch {
        val job = currentJob.value ?: return@launch
        repo.updateJob(job.copy(scheduleCsv = Job.scheduleToCsv(sch)))
        refreshWidget()
    }
    /** Replace the job's full rota (1–4 weeks) and the anchor date used to pick a week. */
    fun updateCurrentJobRota(weeks: List<WeeklySchedule>, anchorEpochDay: Long) = viewModelScope.launch {
        val job = currentJob.value ?: return@launch
        repo.updateJob(job.copy(
            scheduleCsv = weeks.getOrNull(0)?.let(Job.Companion::scheduleToCsv) ?: job.scheduleCsv,
            scheduleCsv2 = weeks.getOrNull(1)?.let(Job.Companion::scheduleToCsv) ?: "",
            scheduleCsv3 = weeks.getOrNull(2)?.let(Job.Companion::scheduleToCsv) ?: "",
            scheduleCsv4 = weeks.getOrNull(3)?.let(Job.Companion::scheduleToCsv) ?: "",
            rotationWeeks = weeks.size.coerceIn(1, 4),
            rotationAnchorEpochDay = anchorEpochDay
        ))
        refreshWidget()
    }

    // --- Records (current job) ---
    suspend fun getDay(epochDay: Long): DayRecord? = repo.getByDay(currentJobId.value, epochDay)
    fun upsert(record: DayRecord) = viewModelScope.launch { repo.upsert(record); refreshWidget() }
    fun clearDay(epochDay: Long) = viewModelScope.launch { repo.deleteDay(currentJobId.value, epochDay); refreshWidget() }
    /** Re-insert previously deleted records — backs the "Undo" action on clear/delete. */
    fun restoreRecords(records: List<DayRecord>) = viewModelScope.launch {
        records.forEach { repo.upsert(it) }
        refreshWidget()
    }
    /** Delete records for the given days of the current job — backs "Undo" on a bulk add. */
    fun removeRecords(epochDays: List<Long>) = viewModelScope.launch {
        epochDays.forEach { repo.deleteDay(currentJobId.value, it) }
        refreshWidget()
    }

    // --- Global settings ---
    fun updateTaxConfig(c: TaxYearConfig) {
        repo.settings.updateTaxConfig(c)
        viewModelScope.launch { refreshWidget() }
    }
    fun resetTaxConfig() {
        repo.settings.resetTaxConfigToDefaults()
        viewModelScope.launch { refreshWidget() }
    }
    fun updateReminders(r: ReminderSettings) {
        repo.settings.updateReminders(r)
        ReminderScheduler.apply(getApplication(), r)
    }
    fun sendTestNotification() = NotificationHelper.notify(
        getApplication(), 1000, "Test reminder", "Notifications are working. You'll get reminders like this."
    )

    fun clearCurrentJobRecords() = viewModelScope.launch { repo.clearJobRecords(currentJobId.value); refreshWidget() }
    fun clearAllData() = viewModelScope.launch { repo.clearAllData(); refreshWidget() }

    /** A full snapshot of everything the app holds — capture before a destructive action to undo it. */
    suspend fun snapshotAll(): BackupManager.Snapshot = repo.snapshot()
    fun restoreSnapshot(snapshot: BackupManager.Snapshot) = viewModelScope.launch {
        repo.restore(snapshot)
        refreshWidget()
    }

    suspend fun buildBackupJson(): String = BackupManager.export(repo.snapshot())
    suspend fun restoreFromJson(json: String) { repo.restore(BackupManager.import(json)); refreshWidget() }
}
