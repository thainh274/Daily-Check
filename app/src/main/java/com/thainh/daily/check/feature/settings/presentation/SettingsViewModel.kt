package com.thainh.daily.check.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.core.backup.BackupManager
import com.thainh.daily.check.core.datastore.AppSettings
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.core.notification.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val backupManager: BackupManager,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setBackground(key: String) {
        viewModelScope.launch { settingsDataStore.setBackground(key) }
    }

    fun setThemeMode(mode: Int) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setHolidays(solar: Boolean, lunar: Boolean) {
        viewModelScope.launch { settingsDataStore.setHolidaysVisibility(solar, lunar) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setNotificationsEnabled(enabled)
            if (enabled) reminderScheduler.rescheduleAll()
        }
    }

    fun saveWorkShift(shift: WorkShiftConfig) {
        viewModelScope.launch {
            settingsDataStore.saveWorkShift(shift)
            reminderScheduler.rescheduleAll()
        }
    }

    fun saveSalaryConfig(config: SalaryConfig) {
        viewModelScope.launch { settingsDataStore.saveSalaryConfig(config) }
    }

    suspend fun exportBackupJson(): String = backupManager.exportJson()

    suspend fun importBackupJson(json: String) {
        backupManager.importJson(json)
        reminderScheduler.rescheduleAll()
    }
}
