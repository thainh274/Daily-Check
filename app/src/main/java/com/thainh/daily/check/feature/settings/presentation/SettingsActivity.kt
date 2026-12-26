package com.thainh.daily.check.feature.settings.presentation

import android.app.TimePickerDialog
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.AppThemeBackground
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.core.locale.AppLanguage
import com.thainh.daily.check.core.locale.LanguageManager
import com.thainh.daily.check.core.ui.BaseActivity
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.ActivitySettingsBinding
import com.thainh.daily.check.databinding.SheetWorkShiftBinding
import com.thainh.daily.check.feature.company.presentation.SalaryConfigSheet
import com.thainh.daily.check.feature.language.presentation.LanguageActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@AndroidEntryPoint
class SettingsActivity : BaseActivity<ActivitySettingsBinding>(ActivitySettingsBinding::inflate) {

    private val viewModel: SettingsViewModel by viewModels()
    private val isBackupBusy = AtomicBoolean(false)

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null || !isBackupBusy.compareAndSet(false, true)) return@registerForActivityResult
        lifecycleScope.launch {
            try {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }
                showToast(getString(R.string.backup_export_success))
            } catch (e: Exception) {
                showToast(getString(R.string.backup_error, e.message ?: ""))
            } finally {
                isBackupBusy.set(false)
            }
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || !isBackupBusy.compareAndSet(false, true)) return@registerForActivityResult
        lifecycleScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Empty file")
                }
                viewModel.importBackupJson(json)
                showToast(getString(R.string.backup_import_success))
            } catch (e: Exception) {
                showToast(getString(R.string.backup_error, e.message ?: ""))
            } finally {
                isBackupBusy.set(false)
            }
        }
    }

    override fun initViewBase() {
        binding.btnBack.setOnClickBounceListener { finish() }

        binding.rowLanguage.setOnClickBounceListener {
            startActivity(Intent(this, LanguageActivity::class.java))
        }

        binding.rowBackground.setOnClickBounceListener { showBackgroundPicker() }
        binding.rowTheme.setOnClickBounceListener { showThemeModePicker() }

        binding.rowWorkShift.setOnClickBounceListener {
            WorkShiftSheet(viewModel.settings.value.workShift) { updated ->
                viewModel.saveWorkShift(updated)
                showToast(getString(R.string.saved_success))
            }.showSafely(supportFragmentManager, "work_shift")
        }

        binding.rowSalaryConfig.setOnClickBounceListener {
            SalaryConfigSheet(viewModel.settings.value.salaryConfig) { cfg ->
                viewModel.saveSalaryConfig(cfg)
                showToast(getString(R.string.saved_success))
            }.showSafely(supportFragmentManager, "salary_cfg")
        }

        binding.switchNotifications.setOnClickListener {
            viewModel.setNotificationsEnabled(binding.switchNotifications.isChecked)
        }
        binding.switchSolarHolidays.setOnClickListener {
            val current = viewModel.settings.value
            viewModel.setHolidays(binding.switchSolarHolidays.isChecked, current.showLunarHolidays)
        }
        binding.switchLunarHolidays.setOnClickListener {
            val current = viewModel.settings.value
            viewModel.setHolidays(current.showSolarHolidays, binding.switchLunarHolidays.isChecked)
        }

        binding.rowExportBackup.setOnClickBounceListener {
            exportLauncher.launch("daily_check_backup.json")
        }
        binding.rowImportBackup.setOnClickBounceListener {
            importLauncher.launch(arrayOf("application/json", "*/*"))
        }
    }

    override fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.settings.collectLatest { st ->
                    val lang = AppLanguage.fromCode(LanguageManager.getLanguageCode(this@SettingsActivity))
                    binding.tvLanguageVal.text = lang.nativeName

                    val bg = AppThemeBackground.fromKey(st.backgroundKey)
                    binding.tvBackgroundVal.text = getString(bg.titleRes)

                    binding.tvThemeVal.text = when (st.themeMode) {
                        AppCompatDelegate.MODE_NIGHT_NO -> getString(R.string.theme_light)
                        AppCompatDelegate.MODE_NIGHT_YES -> getString(R.string.theme_dark)
                        else -> getString(R.string.theme_system)
                    }

                    binding.tvShiftVal.text = "${st.workShift.startTime} - ${st.workShift.endTime}"
                    binding.tvSalaryVal.text = Formatters.formatVnd(st.salaryConfig.baseSalary)

                    if (binding.switchNotifications.isChecked != st.notificationsEnabled) {
                        binding.switchNotifications.isChecked = st.notificationsEnabled
                    }
                    if (binding.switchSolarHolidays.isChecked != st.showSolarHolidays) {
                        binding.switchSolarHolidays.isChecked = st.showSolarHolidays
                    }
                    if (binding.switchLunarHolidays.isChecked != st.showLunarHolidays) {
                        binding.switchLunarHolidays.isChecked = st.showLunarHolidays
                    }
                }
            }
        }
    }

    private fun showBackgroundPicker() {
        val entries = AppThemeBackground.entries
        val labels = entries.map { getString(it.titleRes) }.toTypedArray()
        val currentIdx = entries.indexOfFirst { it.key == LanguageManager.getSavedBackgroundKey(this) }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.setting_background)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosen = entries[which]
                LanguageManager.saveBackgroundKey(this, chosen.key)
                viewModel.setBackground(chosen.key)
                applyAppBackground()
                dialog.dismiss()
            }
            .show()
    }

    private fun showThemeModePicker() {
        val modes = listOf(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM to getString(R.string.theme_system),
            AppCompatDelegate.MODE_NIGHT_NO to getString(R.string.theme_light),
            AppCompatDelegate.MODE_NIGHT_YES to getString(R.string.theme_dark)
        )
        val current = LanguageManager.getSavedThemeMode(this)
        val idx = modes.indexOfFirst { it.first == current }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.setting_theme)
            .setSingleChoiceItems(modes.map { it.second }.toTypedArray(), idx) { dialog, which ->
                val mode = modes[which].first
                LanguageManager.saveAndApplyThemeMode(this, mode)
                viewModel.setThemeMode(mode)
                dialog.dismiss()
            }
            .show()
    }
}

class WorkShiftSheet(
    private val current: WorkShiftConfig = WorkShiftConfig(),
    private val onSave: (WorkShiftConfig) -> Unit = {}
) : BaseBottomSheet<SheetWorkShiftBinding>(SheetWorkShiftBinding::inflate) {

    private var startTime = current.startTime
    private var endTime = current.endTime

    override fun initViewBase() {
        binding.tvStart.text = startTime
        binding.tvEnd.text = endTime
        binding.etBreakMin.setText(current.lunchBreakMinutes.toString())
        binding.etGraceMin.setText(current.lateGraceMinutes.toString())
        binding.switchRemindCheckIn.isChecked = current.remindCheckInOut

        binding.tvStart.setOnClickListener {
            val t = Formatters.parseTimeOrNull(startTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                startTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvStart.text = startTime
            }, t?.hour ?: 8, t?.minute ?: 30, true).show()
        }
        binding.tvEnd.setOnClickListener {
            val t = Formatters.parseTimeOrNull(endTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                endTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvEnd.text = endTime
            }, t?.hour ?: 17, t?.minute ?: 30, true).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            onSave(
                current.copy(
                    startTime = startTime,
                    endTime = endTime,
                    lunchBreakMinutes = binding.etBreakMin.text?.toString()?.toIntOrNull()?.coerceIn(0, 180) ?: 60,
                    lateGraceMinutes = binding.etGraceMin.text?.toString()?.toIntOrNull()?.coerceIn(0, 120) ?: 15,
                    remindCheckInOut = binding.switchRemindCheckIn.isChecked
                )
            )
            dismiss()
        }
    }
}
