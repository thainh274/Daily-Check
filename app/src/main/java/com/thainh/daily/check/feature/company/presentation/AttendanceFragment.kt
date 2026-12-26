package com.thainh.daily.check.feature.company.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.FragmentAttendanceBinding
import com.thainh.daily.check.databinding.ItemAttendanceBinding
import com.thainh.daily.check.databinding.SheetEditAttendanceBinding
import com.thainh.daily.check.feature.company.domain.model.AttendanceDayType
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.OtType
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.util.Locale

@AndroidEntryPoint
class AttendanceFragment : BaseFragment<FragmentAttendanceBinding>(FragmentAttendanceBinding::inflate) {

    private val viewModel: CompanyViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: AttendanceAdapter

    override fun initViewBase() {
        adapter = AttendanceAdapter(
            lateMinutesProvider = { viewModel.computeLateMinutes(it) },
            workedMinutesProvider = { viewModel.computeWorkedMinutes(it) },
            onClick = { record ->
                EditAttendanceSheet(record) { updated ->
                    viewModel.saveAttendance(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_att")
            },
            onDelete = { record ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteAttendance(record.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvAttendance.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvAttendance.adapter = adapter

        binding.btnPrevMonth.setOnClickBounceListener { viewModel.changeAttendanceMonth(-1) }
        binding.btnNextMonth.setOnClickBounceListener { viewModel.changeAttendanceMonth(1) }
        binding.btnCheckIn.setOnClickBounceListener {
            viewModel.quickCheckInNow()
            requireContext().showToast(getString(R.string.saved_success))
        }
        binding.btnCheckOut.setOnClickBounceListener {
            viewModel.quickCheckOutNow()
            requireContext().showToast(getString(R.string.saved_success))
        }
        binding.fabAddAttendance.setOnClickBounceListener {
            EditAttendanceSheet(null) { record ->
                viewModel.saveAttendance(record)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_att")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.attendanceState.collectLatest { state ->
                binding.tvMonth.text = Formatters.formatYearMonth(state.selectedMonth)
                val today = state.todayRecord
                binding.tvTodayIn.text = today?.checkIn?.let { getString(R.string.checked_in_at, it) }
                    ?: getString(R.string.not_checked)
                binding.tvTodayOut.text = today?.checkOut?.let { getString(R.string.checked_out_at, it) }
                    ?: getString(R.string.not_checked)

                binding.tvStatWorkDays.text = state.stats.workDays.toString()
                binding.tvStatLeave.text = state.stats.paidLeaveDays.toString()
                binding.tvStatOt.text = Formatters.formatMinutesAsHours(state.stats.totalOtMinutes)
                binding.tvStatLate.text = state.stats.lateCount.toString()

                adapter.submitList(state.records)
                binding.tvEmpty.visibility = if (state.records.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvAttendance.adapter = null
        super.onDestroyView()
    }
}

private class AttendanceAdapter(
    private val lateMinutesProvider: (AttendanceRecord) -> Int,
    private val workedMinutesProvider: (AttendanceRecord) -> Int,
    private val onClick: (AttendanceRecord) -> Unit,
    private val onDelete: (AttendanceRecord) -> Unit
) : ListAdapter<AttendanceRecord, AttendanceAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemAttendanceBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(ItemAttendanceBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvDate.text = Formatters.formatDate(item.date)
            val worked = workedMinutesProvider(item)
            val inStr = item.checkIn ?: "--:--"
            val outStr = item.checkOut ?: "--:--"
            val otStr = if (item.otMinutes > 0) " · OT ${Formatters.formatMinutesAsHours(item.otMinutes)}" else ""
            tvTimes.text = "$inStr - $outStr (${Formatters.formatMinutesAsHours(worked)})$otStr"

            val late = lateMinutesProvider(item)
            val (badge, colorRes) = when {
                item.dayType == AttendanceDayType.PAID_LEAVE -> ctx.getString(R.string.day_type_paid_leave) to R.color.status_info
                item.dayType == AttendanceDayType.UNPAID_LEAVE -> ctx.getString(R.string.day_type_unpaid_leave) to R.color.status_danger
                item.dayType == AttendanceDayType.HOLIDAY -> ctx.getString(R.string.day_type_holiday) to R.color.status_purple
                item.dayType == AttendanceDayType.OFF -> ctx.getString(R.string.day_type_off) to R.color.text_muted
                late > 0 -> ctx.getString(R.string.late_badge, late) to R.color.status_warning
                else -> ctx.getString(R.string.on_time_badge) to R.color.status_success
            }
            tvStatus.text = badge
            tvStatus.setTextColor(ContextCompat.getColor(ctx, colorRes))
            vDot.backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(ctx, colorRes)
            )

            tvNote.text = item.note
            tvNote.visibility = if (item.note.isBlank()) View.GONE else View.VISIBLE

            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<AttendanceRecord>() {
            override fun areItemsTheSame(a: AttendanceRecord, b: AttendanceRecord) = a.id == b.id && a.date == b.date
            override fun areContentsTheSame(a: AttendanceRecord, b: AttendanceRecord) = a == b
        }
    }
}

class EditAttendanceSheet(
    private val existing: AttendanceRecord? = null,
    private val onSave: (AttendanceRecord) -> Unit = {}
) : BaseBottomSheet<SheetEditAttendanceBinding>(SheetEditAttendanceBinding::inflate) {

    private var selectedDate: LocalDate = existing?.date ?: LocalDate.now()
    private var checkIn: String = existing?.checkIn ?: "08:30"
    private var checkOut: String = existing?.checkOut ?: "17:30"

    override fun initViewBase() {
        binding.tvDatePick.text = Formatters.formatDate(selectedDate)
        binding.tvCheckInPick.text = checkIn
        binding.tvCheckOutPick.text = checkOut
        binding.etOtMinutes.setText((existing?.otMinutes ?: 0).toString())
        binding.etNote.setText(existing?.note.orEmpty())

        when (existing?.dayType ?: AttendanceDayType.WORK) {
            AttendanceDayType.WORK -> binding.chipWork.isChecked = true
            AttendanceDayType.PAID_LEAVE -> binding.chipPaidLeave.isChecked = true
            AttendanceDayType.UNPAID_LEAVE -> binding.chipUnpaidLeave.isChecked = true
            AttendanceDayType.HOLIDAY -> binding.chipHoliday.isChecked = true
            AttendanceDayType.OFF -> binding.chipOff.isChecked = true
        }
        when (existing?.otType ?: OtType.WEEKDAY) {
            OtType.WEEKDAY -> binding.rbOtWeekday.isChecked = true
            OtType.WEEKEND -> binding.rbOtWeekend.isChecked = true
            OtType.HOLIDAY -> binding.rbOtHoliday.isChecked = true
        }

        binding.tvDatePick.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                selectedDate = LocalDate.of(y, m + 1, d)
                binding.tvDatePick.text = Formatters.formatDate(selectedDate)
            }, selectedDate.year, selectedDate.monthValue - 1, selectedDate.dayOfMonth).show()
        }
        binding.tvCheckInPick.setOnClickListener {
            val t = Formatters.parseTimeOrNull(checkIn)
            TimePickerDialog(requireContext(), { _, h, min ->
                checkIn = String.format(Locale.US, "%02d:%02d", h, min)
                binding.tvCheckInPick.text = checkIn
            }, t?.hour ?: 8, t?.minute ?: 30, true).show()
        }
        binding.tvCheckOutPick.setOnClickListener {
            val t = Formatters.parseTimeOrNull(checkOut)
            TimePickerDialog(requireContext(), { _, h, min ->
                checkOut = String.format(Locale.US, "%02d:%02d", h, min)
                binding.tvCheckOutPick.text = checkOut
            }, t?.hour ?: 17, t?.minute ?: 30, true).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val dayType = when {
                binding.chipPaidLeave.isChecked -> AttendanceDayType.PAID_LEAVE
                binding.chipUnpaidLeave.isChecked -> AttendanceDayType.UNPAID_LEAVE
                binding.chipHoliday.isChecked -> AttendanceDayType.HOLIDAY
                binding.chipOff.isChecked -> AttendanceDayType.OFF
                else -> AttendanceDayType.WORK
            }
            val otType = when {
                binding.rbOtWeekend.isChecked -> OtType.WEEKEND
                binding.rbOtHoliday.isChecked -> OtType.HOLIDAY
                else -> OtType.WEEKDAY
            }
            val otMin = binding.etOtMinutes.text?.toString()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            onSave(
                AttendanceRecord(
                    id = existing?.id ?: 0,
                    date = selectedDate,
                    checkIn = if (dayType == AttendanceDayType.WORK) checkIn else null,
                    checkOut = if (dayType == AttendanceDayType.WORK) checkOut else null,
                    dayType = dayType,
                    otMinutes = otMin,
                    otType = otType,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
