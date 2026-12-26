package com.thainh.daily.check.feature.life.presentation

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
import com.thainh.daily.check.databinding.FragmentScheduleBinding
import com.thainh.daily.check.databinding.ItemScheduleBinding
import com.thainh.daily.check.databinding.SheetAddScheduleBinding
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.ScheduleKind
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@AndroidEntryPoint
class ScheduleFragment : BaseFragment<FragmentScheduleBinding>(FragmentScheduleBinding::inflate) {

    private val viewModel: LifeViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: ScheduleAdapter

    override fun initViewBase() {
        adapter = ScheduleAdapter(
            onClick = { item ->
                AddScheduleSheet(item) { updated ->
                    viewModel.saveSchedule(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_sched")
            },
            onDelete = { item ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteSchedule(item.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvSchedules.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvSchedules.adapter = adapter

        val dayChips = listOf(
            binding.chipAll to null,
            binding.chipMon to 1,
            binding.chipTue to 2,
            binding.chipWed to 3,
            binding.chipThu to 4,
            binding.chipFri to 5,
            binding.chipSat to 6,
            binding.chipSun to 7
        )
        dayChips.forEach { (chip, day) ->
            chip.setOnClickListener { viewModel.selectDayOfWeek(day) }
        }

        binding.fabAdd.setOnClickBounceListener {
            AddScheduleSheet(null) { item ->
                viewModel.saveSchedule(item)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_sched")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.filteredSchedules.collectLatest { list ->
                adapter.submitList(list)
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvSchedules.adapter = null
        super.onDestroyView()
    }
}

private class ScheduleAdapter(
    private val onClick: (ScheduleItem) -> Unit,
    private val onDelete: (ScheduleItem) -> Unit
) : ListAdapter<ScheduleItem, ScheduleAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemScheduleBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemScheduleBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        val dayLabels = listOf(
            ctx.getString(R.string.mon_short), ctx.getString(R.string.tue_short),
            ctx.getString(R.string.wed_short), ctx.getString(R.string.thu_short),
            ctx.getString(R.string.fri_short), ctx.getString(R.string.sat_short),
            ctx.getString(R.string.sun_short)
        )
        val dayLabel = dayLabels.getOrElse(item.dayOfWeek - 1) { "T2" }

        with(holder.binding) {
            tvTitle.text = item.title
            tvTime.text = "$dayLabel · ${item.startTime} - ${item.endTime}"
            val isClass = item.kind == ScheduleKind.CLASS
            tvKind.text = ctx.getString(if (isClass) R.string.schedule_class else R.string.schedule_work)
            val color = ContextCompat.getColor(ctx, if (isClass) R.color.accent_company else R.color.accent_life)
            tvKind.setTextColor(color)
            vAccent.backgroundTintList = android.content.res.ColorStateList.valueOf(color)

            val details = mutableListOf<String>()
            if (item.place.isNotBlank()) details.add(item.place)
            if (item.person.isNotBlank()) details.add(item.person)
            if (item.hourlyRate > 0L) details.add("${Formatters.formatVnd(item.hourlyRate)}/h")
            tvDetails.text = details.joinToString(" · ")
            tvDetails.visibility = if (details.isEmpty()) View.GONE else View.VISIBLE

            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ScheduleItem>() {
            override fun areItemsTheSame(a: ScheduleItem, b: ScheduleItem) = a.id == b.id
            override fun areContentsTheSame(a: ScheduleItem, b: ScheduleItem) = a == b
        }
    }
}

class AddScheduleSheet(
    private val existing: ScheduleItem? = null,
    private val onSave: (ScheduleItem) -> Unit = {}
) : BaseBottomSheet<SheetAddScheduleBinding>(SheetAddScheduleBinding::inflate) {

    private var startTime = existing?.startTime ?: "08:00"
    private var endTime = existing?.endTime ?: "10:00"

    override fun initViewBase() {
        binding.etTitle.setText(existing?.title.orEmpty())
        binding.etPlace.setText(existing?.place.orEmpty())
        binding.etPerson.setText(existing?.person.orEmpty())
        if ((existing?.hourlyRate ?: 0L) > 0L) binding.etHourlyRate.setText(existing?.hourlyRate.toString())
        binding.tvStartTime.text = startTime
        binding.tvEndTime.text = endTime

        if (existing?.kind == ScheduleKind.WORK) binding.rbWork.isChecked = true else binding.rbClass.isChecked = true

        val chips = listOf(
            binding.chipMon, binding.chipTue, binding.chipWed,
            binding.chipThu, binding.chipFri, binding.chipSat, binding.chipSun
        )
        val initialDay = (existing?.dayOfWeek ?: 1).coerceIn(1, 7)
        chips[initialDay - 1].isChecked = true

        binding.tvStartTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(startTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                startTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvStartTime.text = startTime
            }, t?.hour ?: 8, t?.minute ?: 0, true).show()
        }
        binding.tvEndTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(endTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                endTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvEndTime.text = endTime
            }, t?.hour ?: 10, t?.minute ?: 0, true).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val title = binding.etTitle.text?.toString()?.trim().orEmpty()
            val startT = Formatters.parseTimeOrNull(startTime)
            val endT = Formatters.parseTimeOrNull(endTime)
            if (title.isBlank() || (startT != null && endT != null && !endT.isAfter(startT))) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val selectedDay = (chips.indexOfFirst { it.isChecked } + 1).coerceIn(1, 7)
            val kind = if (binding.rbWork.isChecked) ScheduleKind.WORK else ScheduleKind.CLASS
            onSave(
                ScheduleItem(
                    id = existing?.id ?: 0,
                    kind = kind,
                    title = title,
                    place = binding.etPlace.text?.toString()?.trim().orEmpty(),
                    person = binding.etPerson.text?.toString()?.trim().orEmpty(),
                    dayOfWeek = selectedDay,
                    startTime = startTime,
                    endTime = endTime,
                    colorHex = if (kind == ScheduleKind.CLASS) "#1E88E5" else "#10B981",
                    hourlyRate = binding.etHourlyRate.text?.toString()?.toLongOrNull() ?: 0L
                )
            )
            dismiss()
        }
    }
}
