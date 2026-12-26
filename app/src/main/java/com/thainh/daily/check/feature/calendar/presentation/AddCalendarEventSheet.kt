package com.thainh.daily.check.feature.calendar.presentation

import android.app.TimePickerDialog
import com.thainh.daily.check.R
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.SheetAddCalendarEventBinding
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDateType
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEventType
import com.thainh.daily.check.feature.calendar.domain.model.RepeatMode
import java.time.LocalDate
import java.util.Locale

class AddCalendarEventSheet(
    private val defaultDate: LocalDate = LocalDate.now(),
    private val existing: CalendarEvent? = null,
    private val onSave: (CalendarEvent) -> Unit = {}
) : BaseBottomSheet<SheetAddCalendarEventBinding>(SheetAddCalendarEventBinding::inflate) {

    private var remindTime = existing?.remindTime ?: "08:00"

    override fun initViewBase() {
        val lunar = LunarCalendarEngine.solarToLunar(defaultDate)

        if (existing != null) {
            binding.etTitle.setText(existing.title)
            binding.etDay.setText(existing.day.toString())
            binding.etMonth.setText(existing.month.toString())
            binding.etRemindDays.setText(existing.remindDaysBefore.toString())
            binding.etNote.setText(existing.note)
            when (existing.type) {
                CalendarEventType.DEATH_ANNIVERSARY -> binding.chipDeath.isChecked = true
                CalendarEventType.ANNIVERSARY -> binding.chipAnniversary.isChecked = true
                CalendarEventType.BIRTHDAY -> binding.chipBirthday.isChecked = true
                CalendarEventType.PERSONAL -> binding.chipPersonal.isChecked = true
            }
            if (existing.dateType == CalendarDateType.LUNAR) {
                binding.rbLunar.isChecked = true
            } else {
                binding.rbSolar.isChecked = true
            }
            when (existing.repeatMode) {
                RepeatMode.YEARLY -> binding.rbYearly.isChecked = true
                RepeatMode.MONTHLY -> binding.rbMonthly.isChecked = true
                RepeatMode.NONE -> binding.rbNone.isChecked = true
            }
        } else {
            binding.chipAnniversary.isChecked = true
            binding.rbSolar.isChecked = true
            binding.rbYearly.isChecked = true
            binding.etDay.setText(defaultDate.dayOfMonth.toString())
            binding.etMonth.setText(defaultDate.monthValue.toString())
            binding.etRemindDays.setText("1")
        }

        binding.tvRemindTime.text = remindTime
        binding.tvRemindTime.setOnClickListener {
            val parts = remindTime.split(":").mapNotNull { it.toIntOrNull() }
            val h = parts.getOrElse(0) { 8 }
            val m = parts.getOrElse(1) { 0 }
            TimePickerDialog(requireContext(), { _, hour, min ->
                remindTime = String.format(Locale.US, "%02d:%02d", hour, min)
                binding.tvRemindTime.text = remindTime
            }, h, m, true).show()
        }

        // Auto switch to lunar date when user picks Death Anniversary (Ngày giỗ)
        binding.chipDeath.setOnCheckedChangeListener { _, checked ->
            if (checked && existing == null) {
                binding.rbLunar.isChecked = true
                binding.etDay.setText(lunar.day.toString())
                binding.etMonth.setText(lunar.month.toString())
            }
        }
        binding.rbLunar.setOnCheckedChangeListener { _, checked ->
            if (checked && existing == null) {
                binding.etDay.setText(lunar.day.toString())
                binding.etMonth.setText(lunar.month.toString())
            }
        }
        binding.rbSolar.setOnCheckedChangeListener { _, checked ->
            if (checked && existing == null) {
                binding.etDay.setText(defaultDate.dayOfMonth.toString())
                binding.etMonth.setText(defaultDate.monthValue.toString())
            }
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val title = binding.etTitle.text?.toString()?.trim().orEmpty()
            val day = binding.etDay.text?.toString()?.toIntOrNull() ?: 0
            val month = binding.etMonth.text?.toString()?.toIntOrNull() ?: 0
            val isLunar = binding.rbLunar.isChecked
            val maxValidDay = when {
                isLunar -> 30
                month in listOf(4, 6, 9, 11) -> 30
                month == 2 -> 29
                else -> 31
            }
            if (title.isBlank() || month !in 1..12 || day !in 1..maxValidDay) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }

            val type = when {
                binding.chipDeath.isChecked -> CalendarEventType.DEATH_ANNIVERSARY
                binding.chipBirthday.isChecked -> CalendarEventType.BIRTHDAY
                binding.chipPersonal.isChecked -> CalendarEventType.PERSONAL
                else -> CalendarEventType.ANNIVERSARY
            }
            val dateType = if (binding.rbLunar.isChecked) CalendarDateType.LUNAR else CalendarDateType.SOLAR
            val repeatMode = when {
                binding.rbMonthly.isChecked -> RepeatMode.MONTHLY
                binding.rbNone.isChecked -> RepeatMode.NONE
                else -> RepeatMode.YEARLY
            }
            val colorHex = when (type) {
                CalendarEventType.DEATH_ANNIVERSARY -> "#7C3AED"
                CalendarEventType.ANNIVERSARY -> "#E53935"
                CalendarEventType.BIRTHDAY -> "#EC4899"
                CalendarEventType.PERSONAL -> "#2563EB"
            }

            onSave(
                CalendarEvent(
                    id = existing?.id ?: 0,
                    title = title,
                    type = type,
                    dateType = dateType,
                    day = day,
                    month = month,
                    year = if (repeatMode == RepeatMode.NONE) defaultDate.year else null,
                    isLeapMonth = existing?.isLeapMonth ?: false,
                    repeatMode = repeatMode,
                    remindDaysBefore = binding.etRemindDays.text?.toString()?.toIntOrNull()?.coerceIn(0, 30) ?: 1,
                    remindTime = remindTime,
                    colorHex = colorHex,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
