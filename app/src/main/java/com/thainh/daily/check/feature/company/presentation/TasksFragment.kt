package com.thainh.daily.check.feature.company.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Paint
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
import com.thainh.daily.check.databinding.FragmentTasksBinding
import com.thainh.daily.check.databinding.ItemTaskBinding
import com.thainh.daily.check.databinding.SheetAddTaskBinding
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.TaskPriority
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.util.Locale

@AndroidEntryPoint
class TasksFragment : BaseFragment<FragmentTasksBinding>(FragmentTasksBinding::inflate) {

    private val viewModel: CompanyViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: TaskAdapter

    override fun initViewBase() {
        adapter = TaskAdapter(
            onToggle = { viewModel.toggleTaskDone(it) },
            onClick = { task ->
                AddTaskSheet(task) { updated ->
                    viewModel.saveTask(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_task")
            },
            onDelete = { task ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteTask(task.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvTasks.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvTasks.adapter = adapter

        binding.chipAll.setOnClickListener { viewModel.setTaskFilter(null) }
        binding.chipTodo.setOnClickListener { viewModel.setTaskFilter(TaskStatus.TODO) }
        binding.chipDoing.setOnClickListener { viewModel.setTaskFilter(TaskStatus.DOING) }
        binding.chipDone.setOnClickListener { viewModel.setTaskFilter(TaskStatus.DONE) }

        binding.fabAdd.setOnClickBounceListener {
            AddTaskSheet(null) { task ->
                viewModel.saveTask(task)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_task")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.filteredTasks.collectLatest { list ->
                adapter.submitList(list)
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvTasks.adapter = null
        super.onDestroyView()
    }
}

private class TaskAdapter(
    private val onToggle: (CompanyTask) -> Unit,
    private val onClick: (CompanyTask) -> Unit,
    private val onDelete: (CompanyTask) -> Unit
) : ListAdapter<CompanyTask, TaskAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemTaskBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            cbDone.setOnCheckedChangeListener(null)
            cbDone.isChecked = item.status == TaskStatus.DONE
            cbDone.setOnCheckedChangeListener { _, _ -> onToggle(item) }

            tvTitle.text = item.title
            tvTitle.paintFlags = if (item.status == TaskStatus.DONE) {
                tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            val duePart = item.dueDate?.let { d ->
                Formatters.formatDate(d) + (item.dueTime?.let { " $it" }.orEmpty())
            }.orEmpty()
            tvSub.text = listOf(duePart, item.description).filter { it.isNotBlank() }.joinToString(" · ")
            tvSub.visibility = if (tvSub.text.isBlank()) View.GONE else View.VISIBLE

            val (prioLabel, colorRes) = when (item.priority) {
                TaskPriority.HIGH -> ctx.getString(R.string.priority_high) to R.color.status_danger
                TaskPriority.MEDIUM -> ctx.getString(R.string.priority_medium) to R.color.status_warning
                TaskPriority.LOW -> ctx.getString(R.string.priority_low) to R.color.status_success
            }
            tvPriority.text = prioLabel
            tvPriority.setTextColor(ContextCompat.getColor(ctx, colorRes))

            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CompanyTask>() {
            override fun areItemsTheSame(a: CompanyTask, b: CompanyTask) = a.id == b.id
            override fun areContentsTheSame(a: CompanyTask, b: CompanyTask) = a == b
        }
    }
}

class AddTaskSheet(
    private val existing: CompanyTask? = null,
    private val onSave: (CompanyTask) -> Unit = {}
) : BaseBottomSheet<SheetAddTaskBinding>(SheetAddTaskBinding::inflate) {

    private var dueDate: LocalDate? = existing?.dueDate ?: LocalDate.now()
    private var dueTime: String? = existing?.dueTime ?: "17:00"

    override fun initViewBase() {
        binding.etTitle.setText(existing?.title.orEmpty())
        binding.etDesc.setText(existing?.description.orEmpty())
        binding.tvDueDate.text = dueDate?.let(Formatters::formatDate) ?: "--/--/----"
        binding.tvDueTime.text = dueTime ?: "--:--"

        when (existing?.priority ?: TaskPriority.MEDIUM) {
            TaskPriority.LOW -> binding.chipLow.isChecked = true
            TaskPriority.MEDIUM -> binding.chipMedium.isChecked = true
            TaskPriority.HIGH -> binding.chipHigh.isChecked = true
        }
        when (existing?.status ?: TaskStatus.TODO) {
            TaskStatus.TODO -> binding.rbTodo.isChecked = true
            TaskStatus.DOING -> binding.rbDoing.isChecked = true
            TaskStatus.DONE -> binding.rbDone.isChecked = true
        }

        binding.tvDueDate.setOnClickListener {
            val base = dueDate ?: LocalDate.now()
            DatePickerDialog(requireContext(), { _, y, m, d ->
                dueDate = LocalDate.of(y, m + 1, d)
                binding.tvDueDate.text = Formatters.formatDate(dueDate!!)
            }, base.year, base.monthValue - 1, base.dayOfMonth).show()
        }
        binding.tvDueTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(dueTime)
            TimePickerDialog(requireContext(), { _, h, min ->
                dueTime = String.format(Locale.US, "%02d:%02d", h, min)
                binding.tvDueTime.text = dueTime
            }, t?.hour ?: 17, t?.minute ?: 0, true).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val title = binding.etTitle.text?.toString()?.trim().orEmpty()
            if (title.isBlank()) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val prio = when {
                binding.chipHigh.isChecked -> TaskPriority.HIGH
                binding.chipLow.isChecked -> TaskPriority.LOW
                else -> TaskPriority.MEDIUM
            }
            val status = when {
                binding.rbDoing.isChecked -> TaskStatus.DOING
                binding.rbDone.isChecked -> TaskStatus.DONE
                else -> TaskStatus.TODO
            }
            onSave(
                CompanyTask(
                    id = existing?.id ?: 0,
                    title = title,
                    description = binding.etDesc.text?.toString()?.trim().orEmpty(),
                    priority = prio,
                    dueDate = dueDate,
                    dueTime = dueTime,
                    status = status,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    completedAt = if (status == TaskStatus.DONE) System.currentTimeMillis() else null
                )
            )
            dismiss()
        }
    }
}
