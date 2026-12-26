package com.thainh.daily.check.core.datastore

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.thainh.daily.check.core.common.AppThemeBackground
import com.thainh.daily.check.core.locale.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "daily_check_settings")

data class WorkShiftConfig(
    val startTime: String = "08:30",
    val endTime: String = "17:30",
    val lunchBreakMinutes: Int = 60,
    val lateGraceMinutes: Int = 15,
    val workDaysMask: Int = 0b0011111, // Mon..Fri
    val remindCheckInOut: Boolean = true
) {
    fun isNightShift(): Boolean {
        val partsS = startTime.split(":").mapNotNull { it.toIntOrNull() }
        val partsE = endTime.split(":").mapNotNull { it.toIntOrNull() }
        if (partsS.size != 2 || partsE.size != 2) return false
        return (partsE[0] * 60 + partsE[1]) < (partsS[0] * 60 + partsS[1])
    }

    fun standardWorkMinutesPerDay(): Int {
        val partsS = startTime.split(":").mapNotNull { it.toIntOrNull() }
        val partsE = endTime.split(":").mapNotNull { it.toIntOrNull() }
        if (partsS.size != 2 || partsE.size != 2) return 480
        val startMin = partsS[0] * 60 + partsS[1]
        var endMin = partsE[0] * 60 + partsE[1]
        if (endMin <= startMin) endMin += 24 * 60
        return (endMin - startMin - lunchBreakMinutes.coerceAtLeast(0)).coerceAtLeast(60)
    }
}

/**
 * Vietnam 2026 default salary & PIT configuration:
 * - Personal deduction: 15,500,000 VND / month
 * - Dependent deduction: 6,200,000 VND / month
 * - Social/Health insurance cap (20 x 2,530,000 base salary from 07/2026): 50,600,000 VND
 * - Employee insurance rates: BHXH 8% + BHYT 1.5% + BHTN 1% = 10.5%
 * - OT multipliers: 150% weekday, 200% weekend, 300% holiday
 * All parameters are user-configurable in Settings.
 */
data class SalaryConfig(
    val baseSalary: Long = 18_000_000L,
    val insuranceSalary: Long = 18_000_000L,
    val standardWorkDays: Int = 22,
    val standardHoursPerDay: Int = 8,
    val taxableAllowance: Long = 0L,
    val taxExemptAllowance: Long = 730_000L,
    val dependentsCount: Int = 0,
    val personalDeduction: Long = 15_500_000L,
    val dependentDeduction: Long = 6_200_000L,
    val insuranceCap: Long = 50_600_000L,
    val bhxhRate: Double = 0.08,
    val bhytRate: Double = 0.015,
    val bhtnRate: Double = 0.01,
    val otWeekdayMultiplier: Double = 1.5,
    val otWeekendMultiplier: Double = 2.0,
    val otHolidayMultiplier: Double = 3.0
)

data class AppSettings(
    val languageCode: String = AppLanguage.DEFAULT.code,
    val isLanguageSelected: Boolean = false,
    val backgroundKey: String = AppThemeBackground.AURORA.key,
    val themeMode: Int = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
    val showSolarHolidays: Boolean = true,
    val showLunarHolidays: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val workShift: WorkShiftConfig = WorkShiftConfig(),
    val salaryConfig: SalaryConfig = SalaryConfig()
)

@Singleton
class SettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val LANG_CODE = stringPreferencesKey("lang_code")
        val LANG_SELECTED = booleanPreferencesKey("lang_selected")
        val BG_KEY = stringPreferencesKey("bg_key")
        val THEME_MODE = intPreferencesKey("theme_mode")
        val SHOW_SOLAR_HOLIDAYS = booleanPreferencesKey("show_solar_holidays")
        val SHOW_LUNAR_HOLIDAYS = booleanPreferencesKey("show_lunar_holidays")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")

        val SHIFT_START = stringPreferencesKey("shift_start")
        val SHIFT_END = stringPreferencesKey("shift_end")
        val SHIFT_BREAK = intPreferencesKey("shift_break")
        val SHIFT_GRACE = intPreferencesKey("shift_grace")
        val SHIFT_DAYS_MASK = intPreferencesKey("shift_days_mask")
        val SHIFT_REMIND = booleanPreferencesKey("shift_remind")

        val BASE_SALARY = longPreferencesKey("base_salary")
        val INS_SALARY = longPreferencesKey("ins_salary")
        val STD_DAYS = intPreferencesKey("std_days")
        val STD_HOURS = intPreferencesKey("std_hours")
        val ALLOW_TAXABLE = longPreferencesKey("allow_taxable")
        val ALLOW_EXEMPT = longPreferencesKey("allow_exempt")
        val DEPENDENTS = intPreferencesKey("dependents")
        val PERSONAL_DED = longPreferencesKey("personal_ded")
        val DEPENDENT_DED = longPreferencesKey("dependent_ded")
        val INS_CAP = longPreferencesKey("ins_cap")
        val BHXH = doublePreferencesKey("bhxh_rate")
        val BHYT = doublePreferencesKey("bhyt_rate")
        val BHTN = doublePreferencesKey("bhtn_rate")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            languageCode = p[Keys.LANG_CODE] ?: AppLanguage.DEFAULT.code,
            isLanguageSelected = p[Keys.LANG_SELECTED] ?: false,
            backgroundKey = p[Keys.BG_KEY] ?: AppThemeBackground.AURORA.key,
            themeMode = p[Keys.THEME_MODE] ?: AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            showSolarHolidays = p[Keys.SHOW_SOLAR_HOLIDAYS] ?: true,
            showLunarHolidays = p[Keys.SHOW_LUNAR_HOLIDAYS] ?: true,
            notificationsEnabled = p[Keys.NOTIF_ENABLED] ?: true,
            workShift = WorkShiftConfig(
                startTime = p[Keys.SHIFT_START] ?: "08:30",
                endTime = p[Keys.SHIFT_END] ?: "17:30",
                lunchBreakMinutes = p[Keys.SHIFT_BREAK] ?: 60,
                lateGraceMinutes = p[Keys.SHIFT_GRACE] ?: 15,
                workDaysMask = p[Keys.SHIFT_DAYS_MASK] ?: 0b0011111,
                remindCheckInOut = p[Keys.SHIFT_REMIND] ?: true
            ),
            salaryConfig = SalaryConfig(
                baseSalary = p[Keys.BASE_SALARY] ?: 18_000_000L,
                insuranceSalary = p[Keys.INS_SALARY] ?: 18_000_000L,
                standardWorkDays = p[Keys.STD_DAYS] ?: 22,
                standardHoursPerDay = p[Keys.STD_HOURS] ?: 8,
                taxableAllowance = p[Keys.ALLOW_TAXABLE] ?: 0L,
                taxExemptAllowance = p[Keys.ALLOW_EXEMPT] ?: 730_000L,
                dependentsCount = p[Keys.DEPENDENTS] ?: 0,
                personalDeduction = p[Keys.PERSONAL_DED] ?: 15_500_000L,
                dependentDeduction = p[Keys.DEPENDENT_DED] ?: 6_200_000L,
                insuranceCap = p[Keys.INS_CAP] ?: 50_600_000L,
                bhxhRate = p[Keys.BHXH] ?: 0.08,
                bhytRate = p[Keys.BHYT] ?: 0.015,
                bhtnRate = p[Keys.BHTN] ?: 0.01
            )
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun setLanguage(code: String, markSelected: Boolean = true) {
        context.dataStore.edit {
            it[Keys.LANG_CODE] = code
            if (markSelected) it[Keys.LANG_SELECTED] = true
        }
    }

    suspend fun setBackground(key: String) {
        context.dataStore.edit { it[Keys.BG_KEY] = key }
    }

    suspend fun setThemeMode(mode: Int) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setHolidaysVisibility(solar: Boolean, lunar: Boolean) {
        context.dataStore.edit {
            it[Keys.SHOW_SOLAR_HOLIDAYS] = solar
            it[Keys.SHOW_LUNAR_HOLIDAYS] = lunar
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIF_ENABLED] = enabled }
    }

    suspend fun saveWorkShift(shift: WorkShiftConfig) {
        context.dataStore.edit {
            it[Keys.SHIFT_START] = shift.startTime
            it[Keys.SHIFT_END] = shift.endTime
            it[Keys.SHIFT_BREAK] = shift.lunchBreakMinutes
            it[Keys.SHIFT_GRACE] = shift.lateGraceMinutes
            it[Keys.SHIFT_DAYS_MASK] = shift.workDaysMask
            it[Keys.SHIFT_REMIND] = shift.remindCheckInOut
        }
    }

    suspend fun saveSalaryConfig(config: SalaryConfig) {
        context.dataStore.edit {
            it[Keys.BASE_SALARY] = config.baseSalary
            it[Keys.INS_SALARY] = config.insuranceSalary
            it[Keys.STD_DAYS] = config.standardWorkDays
            it[Keys.STD_HOURS] = config.standardHoursPerDay
            it[Keys.ALLOW_TAXABLE] = config.taxableAllowance
            it[Keys.ALLOW_EXEMPT] = config.taxExemptAllowance
            it[Keys.DEPENDENTS] = config.dependentsCount
            it[Keys.PERSONAL_DED] = config.personalDeduction
            it[Keys.DEPENDENT_DED] = config.dependentDeduction
            it[Keys.INS_CAP] = config.insuranceCap
            it[Keys.BHXH] = config.bhxhRate
            it[Keys.BHYT] = config.bhytRate
            it[Keys.BHTN] = config.bhtnRate
        }
    }
}
