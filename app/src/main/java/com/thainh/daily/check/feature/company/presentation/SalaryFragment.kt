package com.thainh.daily.check.feature.company.presentation

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.core.ui.view.BarChartView
import com.thainh.daily.check.databinding.FragmentSalaryBinding
import com.thainh.daily.check.databinding.ItemSalaryAdjustmentBinding
import com.thainh.daily.check.databinding.SheetAddAdjustmentBinding
import com.thainh.daily.check.databinding.SheetSalaryConfigBinding
import com.thainh.daily.check.feature.company.domain.model.AdjustmentType
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.YearMonth

@AndroidEntryPoint
class SalaryFragment : BaseFragment<FragmentSalaryBinding>(FragmentSalaryBinding::inflate) {

    private val viewModel: CompanyViewModel by viewModels({ requireParentFragment() })
    private lateinit var adjAdapter: AdjustmentAdapter

    override fun initViewBase() {
        adjAdapter = AdjustmentAdapter { adj ->
            viewModel.deleteAdjustment(adj.id)
            requireContext().showToast(getString(R.string.deleted_success))
        }
        binding.rcvAdjustments.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvAdjustments.adapter = adjAdapter

        binding.btnPrevMonth.setOnClickBounceListener { viewModel.changeSalaryMonth(-1) }
        binding.btnNextMonth.setOnClickBounceListener { viewModel.changeSalaryMonth(1) }

        binding.btnSalaryConfig.setOnClickBounceListener {
            SalaryConfigSheet(viewModel.salaryState.value.config) { cfg ->
                viewModel.saveSalaryConfig(cfg)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "salary_cfg")
        }
        binding.btnAddAdjustment.setOnClickBounceListener {
            AddAdjustmentSheet(viewModel.salaryState.value.selectedMonth) { adj ->
                viewModel.addAdjustment(adj)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_adj")
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSixMonthHistory()
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.salaryState.collectLatest { state ->
                binding.tvMonth.text = Formatters.formatYearMonth(state.selectedMonth)
                val b = state.breakdown ?: return@collectLatest
                binding.tvNetSalary.text = Formatters.formatVnd(b.netSalary)
                binding.tvPaidDaysSub.text = "${b.paidWorkDays}/${b.standardWorkDays} ${getString(R.string.work_days)}"

                binding.tvGrossValue.text = Formatters.formatVnd(b.grossSalary)
                binding.tvWorkSalaryValue.text = Formatters.formatVnd(b.workSalary)
                binding.tvOtValue.text = Formatters.formatVnd(b.otSalary)
                binding.tvAllowanceValue.text = Formatters.formatVnd(b.taxableAllowance + b.taxExemptAllowance)
                binding.tvBonusValue.text = Formatters.formatVnd(b.totalBonus)
                binding.tvInsuranceValue.text = "-${Formatters.formatVnd(b.totalInsurance)}"
                binding.tvPitValue.text = "-${Formatters.formatVnd(b.pitTax)}"
                binding.tvDeductionValue.text = "-${Formatters.formatVnd(b.otherDeductions)}"

                adjAdapter.submitList(state.adjustments)
                binding.tvEmptyAdj.visibility = if (state.adjustments.isEmpty()) View.VISIBLE else View.GONE

                val barColor = ContextCompat.getColor(requireContext(), R.color.accent_company)
                val chartEntries = state.sixMonthHistory.map { (ym, net) ->
                    BarChartView.Entry("T${ym.monthValue}", net, barColor)
                }
                binding.barChartSalary.setData(chartEntries)
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvAdjustments.adapter = null
        super.onDestroyView()
    }
}

private class AdjustmentAdapter(
    private val onDelete: (SalaryAdjustment) -> Unit
) : ListAdapter<SalaryAdjustment, AdjustmentAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemSalaryAdjustmentBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemSalaryAdjustmentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvTitle.text = item.title
            tvNote.text = item.note
            tvNote.visibility = if (item.note.isBlank()) View.GONE else View.VISIBLE
            val isBonus = item.type == AdjustmentType.BONUS
            tvAmount.text = if (isBonus) "+${Formatters.formatVnd(item.amount)}" else "-${Formatters.formatVnd(item.amount)}"
            tvAmount.setTextColor(
                ContextCompat.getColor(ctx, if (isBonus) R.color.status_success else R.color.status_danger)
            )
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SalaryAdjustment>() {
            override fun areItemsTheSame(a: SalaryAdjustment, b: SalaryAdjustment) = a.id == b.id
            override fun areContentsTheSame(a: SalaryAdjustment, b: SalaryAdjustment) = a == b
        }
    }
}

class SalaryConfigSheet(
    private val current: SalaryConfig = SalaryConfig(),
    private val onSave: (SalaryConfig) -> Unit = {}
) : BaseBottomSheet<SheetSalaryConfigBinding>(SheetSalaryConfigBinding::inflate) {

    override fun initViewBase() {
        bindConfig(current)

        binding.btnRestore2026.setOnClickListener {
            bindConfig(
                current.copy(
                    personalDeduction = 15_500_000L,
                    dependentDeduction = 6_200_000L,
                    insuranceCap = 50_600_000L
                )
            )
        }
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val base = binding.etBaseSalary.text?.toString()?.toLongOrNull() ?: current.baseSalary
            val ins = binding.etInsSalary.text?.toString()?.toLongOrNull() ?: base
            val days = binding.etStdDays.text?.toString()?.toIntOrNull()?.coerceIn(1, 31) ?: 22
            val deps = binding.etDependents.text?.toString()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val allowTax = binding.etAllowTaxable.text?.toString()?.toLongOrNull() ?: 0L
            val allowExempt = binding.etAllowExempt.text?.toString()?.toLongOrNull() ?: 0L
            val personalDed = binding.etPersonalDed.text?.toString()?.toLongOrNull() ?: 15_500_000L
            val depDed = binding.etDependentDed.text?.toString()?.toLongOrNull() ?: 6_200_000L
            val insCap = binding.etInsCap.text?.toString()?.toLongOrNull() ?: 50_600_000L

            onSave(
                current.copy(
                    baseSalary = base,
                    insuranceSalary = ins,
                    standardWorkDays = days,
                    dependentsCount = deps,
                    taxableAllowance = allowTax,
                    taxExemptAllowance = allowExempt,
                    personalDeduction = personalDed,
                    dependentDeduction = depDed,
                    insuranceCap = insCap
                )
            )
            dismiss()
        }
    }

    private fun bindConfig(c: SalaryConfig) {
        binding.etBaseSalary.setText(c.baseSalary.toString())
        binding.etInsSalary.setText(c.insuranceSalary.toString())
        binding.etStdDays.setText(c.standardWorkDays.toString())
        binding.etDependents.setText(c.dependentsCount.toString())
        binding.etAllowTaxable.setText(c.taxableAllowance.toString())
        binding.etAllowExempt.setText(c.taxExemptAllowance.toString())
        binding.etPersonalDed.setText(c.personalDeduction.toString())
        binding.etDependentDed.setText(c.dependentDeduction.toString())
        binding.etInsCap.setText(c.insuranceCap.toString())
    }
}

class AddAdjustmentSheet(
    private val month: YearMonth = YearMonth.now(),
    private val onSave: (SalaryAdjustment) -> Unit = {}
) : BaseBottomSheet<SheetAddAdjustmentBinding>(SheetAddAdjustmentBinding::inflate) {

    override fun initViewBase() {
        binding.rbBonus.isChecked = true
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val title = binding.etTitle.text?.toString()?.trim().orEmpty()
            val amount = binding.etAmount.text?.toString()?.toLongOrNull() ?: 0L
            if (title.isBlank() || amount <= 0L) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            onSave(
                SalaryAdjustment(
                    yearMonth = month.toString(),
                    type = if (binding.rbBonus.isChecked) AdjustmentType.BONUS else AdjustmentType.DEDUCTION,
                    title = title,
                    amount = amount,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
