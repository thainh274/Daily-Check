package com.thainh.daily.check.feature.life.presentation

import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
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
import com.thainh.daily.check.databinding.FragmentTimelineBinding
import com.thainh.daily.check.databinding.ItemTimelineBinding
import com.thainh.daily.check.databinding.SheetAddTimelineBinding
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import com.thainh.daily.check.feature.life.domain.model.UnifiedTimelineItem
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.util.Locale

@AndroidEntryPoint
class TimelineFragment : BaseFragment<FragmentTimelineBinding>(FragmentTimelineBinding::inflate) {

    private val viewModel: LifeViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: TimelineAdapter

    override fun initViewBase() {
        adapter = TimelineAdapter(
            onToggle = { entry -> viewModel.toggleTimelineDone(entry.id, !entry.isDone) },
            onEdit = { entry ->
                AddTimelineSheet(entry.date, entry) { updated ->
                    viewModel.saveTimelineEntry(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_tl")
            },
            onDelete = { entry ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteTimelineEntry(entry.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvTimeline.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvTimeline.adapter = adapter

        binding.btnPrevDay.setOnClickBounceListener { viewModel.shiftTimelineDate(-1) }
        binding.btnNextDay.setOnClickBounceListener { viewModel.shiftTimelineDate(1) }
        binding.btnToday.setOnClickBounceListener { viewModel.resetTimelineToday() }
        binding.fabAdd.setOnClickBounceListener {
            AddTimelineSheet(viewModel.selectedTimelineDate.value, null) { entry ->
                viewModel.saveTimelineEntry(entry)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_tl")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.selectedTimelineDate.collectLatest { date ->
                binding.tvDateTitle.text = Formatters.formatDate(date)
            }
        }
        launchWhenStarted {
            viewModel.unifiedTimeline.collectLatest { items ->
                adapter.submitList(items)
                binding.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvTimeline.adapter = null
        super.onDestroyView()
    }
}

class TimelineAdapter(
    private val onToggle: ((TimelineEntry) -> Unit)? = null,
    private val onEdit: ((TimelineEntry) -> Unit)? = null,
    private val onDelete: ((TimelineEntry) -> Unit)? = null
) : ListAdapter<UnifiedTimelineItem, TimelineAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemTimelineBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemTimelineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvTime.text = item.startTime
            tvEndTime.text = item.endTime.orEmpty()
            tvEndTime.visibility = if (item.endTime.isNullOrBlank()) View.GONE else View.VISIBLE
            tvTitle.text = item.title
            tvTitle.paintFlags = if (item.isDone) {
                tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            tvSubtitle.text = item.subtitle
            tvSubtitle.visibility = if (item.subtitle.isBlank()) View.GONE else View.VISIBLE
            tvSource.text = item.source.label
            runCatching {
                val color = Color.parseColor(item.source.colorHex)
                vNode.backgroundTintList = ColorStateList.valueOf(color)
                tvSource.setTextColor(color)
            }

            val editable = item.editableEntry
            cbDone.visibility = if (editable != null && onToggle != null) View.VISIBLE else View.GONE
            btnDelete.visibility = if (editable != null && onDelete != null) View.VISIBLE else View.GONE

            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = item.isDone
            cbDone.setOnCheckedChangeListener { _, _ -> editable?.let { onToggle?.invoke(it) } }
            root.setOnClickListener { editable?.let { onEdit?.invoke(it) } }
            btnDelete.setOnClickListener { editable?.let { onDelete?.invoke(it) } }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<UnifiedTimelineItem>() {
            override fun areItemsTheSame(a: UnifiedTimelineItem, b: UnifiedTimelineItem) = a.key == b.key
            override fun areContentsTheSame(a: UnifiedTimelineItem, b: UnifiedTimelineItem) = a == b
        }
    }
}

class AddTimelineSheet(
    private val date: LocalDate = LocalDate.now(),
    private val existing: TimelineEntry? = null,
    private val onSave: (TimelineEntry) -> Unit = {}
) : BaseBottomSheet<SheetAddTimelineBinding>(SheetAddTimelineBinding::inflate) {

    private var startTime = existing?.startTime ?: "09:00"
    private var endTime = existing?.endTime ?: "10:00"

    override fun initViewBase() {
        binding.etTitle.setText(existing?.title.orEmpty())
        binding.etNote.setText(existing?.note.orEmpty())
        binding.tvStartTime.text = startTime
        binding.tvEndTime.text = endTime

        binding.tvStartTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(startTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                startTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvStartTime.text = startTime
            }, t?.hour ?: 9, t?.minute ?: 0, true).show()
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
            if (title.isBlank()) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            onSave(
                TimelineEntry(
                    id = existing?.id ?: 0,
                    date = date,
                    startTime = startTime,
                    endTime = endTime,
                    title = title,
                    isDone = existing?.isDone ?: false,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
