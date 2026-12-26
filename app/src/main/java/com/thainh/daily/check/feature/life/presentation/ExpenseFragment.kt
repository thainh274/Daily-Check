package com.thainh.daily.check.feature.life.presentation

import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.core.ui.view.DonutChartView
import com.thainh.daily.check.databinding.FragmentExpenseBinding
import com.thainh.daily.check.databinding.ItemTransactionBinding
import com.thainh.daily.check.databinding.SheetAddTransactionBinding
import com.thainh.daily.check.feature.life.domain.model.BudgetAlertLevel
import com.thainh.daily.check.feature.life.domain.model.ExpenseCategory
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.TransactionType
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.LocalTime

@AndroidEntryPoint
class ExpenseFragment : BaseFragment<FragmentExpenseBinding>(FragmentExpenseBinding::inflate) {

    private val viewModel: LifeViewModel by viewModels({ requireParentFragment() })
    private lateinit var adapter: TransactionAdapter

    override fun initViewBase() {
        adapter = TransactionAdapter(
            onClick = { tx ->
                AddTransactionSheet(viewModel.expenseState.value.categories, tx) { updated ->
                    viewModel.saveTransaction(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_tx")
            },
            onDelete = { tx ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteTransaction(tx.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvTransactions.adapter = adapter

        binding.btnPrevMonth.setOnClickBounceListener { viewModel.changeExpenseMonth(-1) }
        binding.btnNextMonth.setOnClickBounceListener { viewModel.changeExpenseMonth(1) }

        binding.btnSetBudget.setOnClickBounceListener {
            val density = resources.displayMetrics.density
            val input = EditText(requireContext()).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                hint = getString(R.string.amount_hint)
                val current = viewModel.expenseState.value.summary.budgetLimit
                if (current > 0L) setText(current.toString())
            }
            val container = FrameLayout(requireContext()).apply {
                val hPad = (20 * density).toInt()
                val vPad = (8 * density).toInt()
                setPadding(hPad, vPad, hPad, 0)
                addView(input)
            }
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.set_budget)
                .setView(container)
                .setPositiveButton(R.string.save) { _, _ ->
                    val v = input.text.toString().toLongOrNull() ?: 0L
                    if (v > 0L) {
                        viewModel.saveBudget(v)
                        requireContext().showToast(getString(R.string.saved_success))
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        binding.fabAdd.setOnClickBounceListener {
            AddTransactionSheet(viewModel.expenseState.value.categories, null) { tx ->
                viewModel.saveTransaction(tx)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_tx")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.expenseState.collectLatest { state ->
                binding.tvMonth.text = Formatters.formatYearMonth(state.selectedMonth)
                val s = state.summary
                binding.tvIncome.text = Formatters.formatCompactVnd(s.totalIncome)
                binding.tvExpense.text = Formatters.formatCompactVnd(s.totalExpense)
                binding.tvBalance.text = Formatters.formatCompactVnd(s.balance)

                if (s.budgetLimit > 0L) {
                    binding.tvBudgetLabel.text = getString(
                        R.string.budget_progress,
                        Formatters.formatCompactVnd(s.totalExpense),
                        Formatters.formatCompactVnd(s.budgetLimit),
                        s.budgetPercent
                    )
                    binding.progressBudget.progress = s.budgetPercent.coerceIn(0, 100)
                    when (s.budgetAlert) {
                        BudgetAlertLevel.EXCEEDED_100 -> {
                            binding.tvBudgetAlert.visibility = View.VISIBLE
                            binding.tvBudgetAlert.text = getString(R.string.budget_warning_100)
                            binding.tvBudgetAlert.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_danger))
                        }
                        BudgetAlertLevel.WARNING_80 -> {
                            binding.tvBudgetAlert.visibility = View.VISIBLE
                            binding.tvBudgetAlert.text = getString(R.string.budget_warning_80)
                            binding.tvBudgetAlert.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_warning))
                        }
                        BudgetAlertLevel.NONE -> binding.tvBudgetAlert.visibility = View.GONE
                    }
                } else {
                    binding.tvBudgetLabel.text = getString(R.string.no_budget_set)
                    binding.progressBudget.progress = 0
                    binding.tvBudgetAlert.visibility = View.GONE
                }

                val slices = s.byCategory.map {
                    DonutChartView.Slice(
                        label = it.categoryName,
                        value = it.amount.toFloat(),
                        color = runCatching { Color.parseColor(it.colorHex) }.getOrDefault(Color.GRAY)
                    )
                }
                binding.donutChart.setData(
                    items = slices,
                    title = Formatters.formatCompactVnd(s.totalExpense),
                    subtitle = getString(R.string.expense_spend)
                )
                binding.tvLegend.text = if (s.byCategory.isEmpty()) {
                    getString(R.string.empty_list)
                } else {
                    s.byCategory.take(5).joinToString("\n") {
                        "● ${it.categoryName}: ${Formatters.formatVnd(it.amount)}"
                    }
                }

                adapter.submitList(state.transactions)
                binding.tvEmpty.visibility = if (state.transactions.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvTransactions.adapter = null
        super.onDestroyView()
    }
}

private class TransactionAdapter(
    private val onClick: (ExpenseTransaction) -> Unit,
    private val onDelete: (ExpenseTransaction) -> Unit
) : ListAdapter<ExpenseTransaction, TransactionAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvCategory.text = item.categoryName.ifBlank { "Giao dịch" }
            tvDateNote.text = buildString {
                append(Formatters.formatDate(item.date))
                append(" ")
                append(item.time)
                if (item.note.isNotBlank()) {
                    append(" · ")
                    append(item.note)
                }
            }
            val isIncome = item.type == TransactionType.INCOME
            tvAmount.text = if (isIncome) "+${Formatters.formatVnd(item.amount)}" else "-${Formatters.formatVnd(item.amount)}"
            tvAmount.setTextColor(
                ContextCompat.getColor(ctx, if (isIncome) R.color.status_success else R.color.status_danger)
            )
            runCatching {
                vColorDot.backgroundTintList = ColorStateList.valueOf(Color.parseColor(item.categoryColorHex))
            }
            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ExpenseTransaction>() {
            override fun areItemsTheSame(a: ExpenseTransaction, b: ExpenseTransaction) = a.id == b.id
            override fun areContentsTheSame(a: ExpenseTransaction, b: ExpenseTransaction) = a == b
        }
    }
}

class AddTransactionSheet(
    private val categories: List<ExpenseCategory> = emptyList(),
    private val existing: ExpenseTransaction? = null,
    private val onSave: (ExpenseTransaction) -> Unit = {}
) : BaseBottomSheet<SheetAddTransactionBinding>(SheetAddTransactionBinding::inflate) {

    private var selectedDate: LocalDate = existing?.date ?: LocalDate.now()
    private var selectedCategoryId: Long = existing?.categoryId ?: -1L
    private var currentType: TransactionType = existing?.type ?: TransactionType.EXPENSE

    override fun initViewBase() {
        if (currentType == TransactionType.INCOME) binding.rbIncome.isChecked = true else binding.rbExpense.isChecked = true
        if (existing != null) {
            binding.etAmount.setText(existing.amount.toString())
            binding.etNote.setText(existing.note)
        }
        binding.tvDate.text = Formatters.formatDate(selectedDate)
        rebuildCategoryChips()

        binding.rbExpense.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                currentType = TransactionType.EXPENSE
                rebuildCategoryChips()
            }
        }
        binding.rbIncome.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                currentType = TransactionType.INCOME
                rebuildCategoryChips()
            }
        }

        binding.tvDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                selectedDate = LocalDate.of(y, m + 1, d)
                binding.tvDate.text = Formatters.formatDate(selectedDate)
            }, selectedDate.year, selectedDate.monthValue - 1, selectedDate.dayOfMonth).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val amount = binding.etAmount.text?.toString()?.toLongOrNull() ?: 0L
            if (amount <= 0L || selectedCategoryId <= 0L) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val cat = categories.firstOrNull { it.id == selectedCategoryId }
            onSave(
                ExpenseTransaction(
                    id = existing?.id ?: 0,
                    type = currentType,
                    amount = amount,
                    categoryId = selectedCategoryId,
                    categoryName = cat?.name.orEmpty(),
                    categoryColorHex = cat?.colorHex ?: "#64748B",
                    date = selectedDate,
                    time = existing?.time ?: Formatters.formatTime(LocalTime.now()),
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }

    private fun rebuildCategoryChips() {
        val matching = categories.filter { it.type == currentType }
        binding.chipGroupCategories.removeAllViews()
        if (matching.none { it.id == selectedCategoryId }) {
            selectedCategoryId = matching.firstOrNull()?.id ?: -1L
        }
        matching.forEach { cat ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = cat.name
                isCheckable = true
                isChecked = cat.id == selectedCategoryId
                setOnClickListener { selectedCategoryId = cat.id }
            }
            binding.chipGroupCategories.addView(chip)
        }
    }
}
