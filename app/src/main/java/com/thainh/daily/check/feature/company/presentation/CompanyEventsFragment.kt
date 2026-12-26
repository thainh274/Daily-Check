package com.thainh.daily.check.feature.company.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import com.thainh.daily.check.databinding.FragmentCompanyEventsBinding
import com.thainh.daily.check.databinding.ItemCompanyEventBinding
import com.thainh.daily.check.databinding.SheetAddCompanyEventBinding
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.util.Locale

@AndroidEntryPoint
class CompanyEventsFragment : BaseFragment<FragmentCompanyEventsBinding>(FragmentCompanyEventsBinding::inflate) {

    private val viewModel: CompanyViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: CompanyEventAdapter

    override fun initViewBase() {
        adapter = CompanyEventAdapter(
            onClick = { ev ->
                AddCompanyEventSheet(ev) { updated ->
                    viewModel.saveCompanyEvent(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_co_ev")
            },
            onDelete = { ev ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteCompanyEvent(ev.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvEvents.adapter = adapter

        binding.fabAdd.setOnClickBounceListener {
            AddCompanyEventSheet(null) { ev ->
                viewModel.saveCompanyEvent(ev)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_co_ev")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.companyEvents.collectLatest { list ->
                adapter.submitList(list)
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvEvents.adapter = null
        super.onDestroyView()
    }
}

private class CompanyEventAdapter(
    private val onClick: (CompanyEvent) -> Unit,
    private val onDelete: (CompanyEvent) -> Unit
) : ListAdapter<CompanyEvent, CompanyEventAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemCompanyEventBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemCompanyEventBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvTitle.text = item.title
            val endPart = item.endTime?.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
            tvDateTime.text = "${Formatters.formatDate(item.date)} · ${item.startTime}$endPart"
            tvLocation.text = item.location
            tvLocation.visibility = if (item.location.isBlank()) View.GONE else View.VISIBLE
            tvDesc.text = item.description
            tvDesc.visibility = if (item.description.isBlank()) View.GONE else View.VISIBLE
            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CompanyEvent>() {
            override fun areItemsTheSame(a: CompanyEvent, b: CompanyEvent) = a.id == b.id
            override fun areContentsTheSame(a: CompanyEvent, b: CompanyEvent) = a == b
        }
    }
}

class AddCompanyEventSheet(
    private val existing: CompanyEvent? = null,
    private val onSave: (CompanyEvent) -> Unit = {}
) : BaseBottomSheet<SheetAddCompanyEventBinding>(SheetAddCompanyEventBinding::inflate) {

    private var date: LocalDate = existing?.date ?: LocalDate.now()
    private var startTime: String = existing?.startTime ?: "09:00"
    private var endTime: String = existing?.endTime ?: "10:00"

    override fun initViewBase() {
        binding.etTitle.setText(existing?.title.orEmpty())
        binding.etLocation.setText(existing?.location.orEmpty())
        binding.etDesc.setText(existing?.description.orEmpty())
        binding.tvDate.text = Formatters.formatDate(date)
        binding.tvStartTime.text = startTime
        binding.tvEndTime.text = endTime

        binding.tvDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                date = LocalDate.of(y, m + 1, d)
                binding.tvDate.text = Formatters.formatDate(date)
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
        binding.tvStartTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(startTime)
            TimePickerDialog(requireContext(), { _, h, min ->
                startTime = String.format(Locale.US, "%02d:%02d", h, min)
                binding.tvStartTime.text = startTime
            }, t?.hour ?: 9, t?.minute ?: 0, true).show()
        }
        binding.tvEndTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(endTime)
            TimePickerDialog(requireContext(), { _, h, min ->
                endTime = String.format(Locale.US, "%02d:%02d", h, min)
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
                CompanyEvent(
                    id = existing?.id ?: 0,
                    title = title,
                    date = date,
                    startTime = startTime,
                    endTime = endTime,
                    location = binding.etLocation.text?.toString()?.trim().orEmpty(),
                    description = binding.etDesc.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
