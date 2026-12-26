package com.thainh.daily.check.feature.calendar.presentation

import android.graphics.Color
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.kizitonwose.calendar.view.MonthDayBinder
import com.kizitonwose.calendar.view.ViewContainer
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.FragmentCalendarBinding
import com.thainh.daily.check.databinding.ItemCalendarDayBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@AndroidEntryPoint
class CalendarFragment : BaseFragment<FragmentCalendarBinding>(FragmentCalendarBinding::inflate) {

    private val viewModel: CalendarViewModel by viewModels()
    private lateinit var eventAdapter: CalendarEventAdapter
    private var currentSelected: LocalDate = LocalDate.now()
    private var lastCalendarRenderSignature: Int = 0

    inner class DayViewContainer(view: View) : ViewContainer(view) {
        val cellBinding = ItemCalendarDayBinding.bind(view)
        lateinit var day: CalendarDay

        init {
            view.setOnClickListener {
                if (day.position == DayPosition.MonthDate) {
                    val old = currentSelected
                    currentSelected = day.date
                    viewModel.selectDate(day.date)
                    binding.calendarView.notifyDateChanged(old)
                    binding.calendarView.notifyDateChanged(day.date)
                }
            }
        }
    }

    override fun initViewBase() {
        setupCalendarGrid()
        setupEventsList()

        binding.btnPrevMonth.setOnClickBounceListener {
            val prev = viewModel.uiState.value.visibleMonth.minusMonths(1)
            binding.calendarView.smoothScrollToMonth(prev)
        }
        binding.btnNextMonth.setOnClickBounceListener {
            val next = viewModel.uiState.value.visibleMonth.plusMonths(1)
            binding.calendarView.smoothScrollToMonth(next)
        }
        binding.btnToday.setOnClickBounceListener {
            val today = LocalDate.now()
            val old = currentSelected
            currentSelected = today
            viewModel.selectDate(today)
            binding.calendarView.smoothScrollToMonth(YearMonth.from(today))
            binding.calendarView.notifyDateChanged(old)
            binding.calendarView.notifyDateChanged(today)
        }
        binding.fabAddEvent.setOnClickBounceListener {
            AddCalendarEventSheet(defaultDate = currentSelected) { event ->
                viewModel.saveEvent(event)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_cal_event")
        }
    }

    private fun setupCalendarGrid() {
        val currentMonth = YearMonth.now()
        binding.calendarView.dayBinder = object : MonthDayBinder<DayViewContainer> {
            override fun create(view: View) = DayViewContainer(view)

            override fun bind(container: DayViewContainer, data: CalendarDay) {
                container.day = data
                val b = container.cellBinding
                val ctx = b.root.context
                val date = data.date
                val lunar = LunarCalendarEngine.solarToLunar(date)

                b.tvSolarDay.text = date.dayOfMonth.toString()
                b.tvLunarDay.text = lunar.shortLabel()

                if (data.position != DayPosition.MonthDate) {
                    b.root.alpha = 0.28f
                    b.root.background = null
                    b.dotHoliday.visibility = View.GONE
                    b.dotEvent.visibility = View.GONE
                    return
                }

                b.root.alpha = 1f
                val isSelected = date == currentSelected
                val isToday = date == LocalDate.now()
                val hasHoliday = viewModel.hasHolidayOn(date)
                val hasEvent = viewModel.hasUserEventOn(date)

                b.dotHoliday.visibility = if (hasHoliday) View.VISIBLE else View.GONE
                b.dotEvent.visibility = if (hasEvent) View.VISIBLE else View.GONE

                when {
                    isSelected -> {
                        b.root.setBackgroundResource(R.drawable.bg_calendar_selected)
                        b.tvSolarDay.setTextColor(Color.WHITE)
                        b.tvLunarDay.setTextColor(Color.parseColor("#E0E7FF"))
                    }
                    isToday -> {
                        b.root.setBackgroundResource(R.drawable.bg_calendar_today)
                        b.tvSolarDay.setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                        b.tvLunarDay.setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                    }
                    else -> {
                        b.root.background = null
                        val isRedDay = date.dayOfWeek == DayOfWeek.SUNDAY || hasHoliday
                        b.tvSolarDay.setTextColor(
                            ContextCompat.getColor(
                                ctx,
                                if (isRedDay) R.color.accent_calendar else R.color.text_primary
                            )
                        )
                        val isSpecialLunar = lunar.day == 1 || lunar.day == 15
                        b.tvLunarDay.setTextColor(
                            ContextCompat.getColor(
                                ctx,
                                if (isSpecialLunar) R.color.accent_calendar else R.color.text_muted
                            )
                        )
                    }
                }
            }
        }

        binding.calendarView.monthScrollListener = { month ->
            viewModel.onMonthScrolled(month.yearMonth)
            updateMonthHeader(month.yearMonth)
        }

        binding.calendarView.setup(
            startMonth = currentMonth.minusYears(50),
            endMonth = currentMonth.plusYears(50),
            firstDayOfWeek = DayOfWeek.MONDAY
        )
        binding.calendarView.scrollToMonth(currentMonth)
        updateMonthHeader(currentMonth)
    }

    private fun setupEventsList() {
        eventAdapter = CalendarEventAdapter(
            onEdit = { event ->
                AddCalendarEventSheet(defaultDate = currentSelected, existing = event) { updated ->
                    viewModel.saveEvent(updated)
                    requireContext().showToast(getString(R.string.saved_success))
                }.showSafely(childFragmentManager, "edit_cal_event")
            },
            onDelete = { event ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ ->
                        viewModel.deleteEvent(event.id)
                        requireContext().showToast(getString(R.string.deleted_success))
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvDayEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvDayEvents.adapter = eventAdapter
    }

    private fun updateMonthHeader(ym: YearMonth) {
        binding.tvMonthTitle.text = Formatters.formatYearMonth(ym)
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.uiState.collectLatest { state ->
                currentSelected = state.selectedDate
                updateMonthHeader(state.visibleMonth)
                val renderSig = Triple(state.events, state.showSolarHolidays, state.showLunarHolidays).hashCode()
                if (renderSig != lastCalendarRenderSignature) {
                    lastCalendarRenderSignature = renderSig
                    binding.calendarView.notifyCalendarChanged()
                }

                val summary = state.selectedSummary ?: return@collectLatest
                binding.tvSelectedSolar.text = Formatters.formatDate(summary.solarDate)
                val leapSuffix = if (summary.isLeapMonth) getString(R.string.lunar_leap_suffix) else ""
                binding.tvSelectedLunar.text = getString(
                    R.string.lunar_date_label,
                    summary.lunarDay,
                    summary.lunarMonth,
                    leapSuffix,
                    summary.canChiYear
                )
                binding.tvCanChi.text = getString(
                    R.string.can_chi_day,
                    summary.canChiDay,
                    summary.canChiMonth
                ) + " · " + getString(R.string.solar_term_label, summary.solarTerm)
                binding.tvAuspicious.text = getString(R.string.auspicious_hours, summary.auspiciousHours)

                eventAdapter.submitList(summary.events)
                binding.tvEmptyEvents.visibility = if (summary.events.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.calendarView.dayBinder = null
        binding.calendarView.monthScrollListener = null
        binding.rcvDayEvents.adapter = null
        super.onDestroyView()
    }
}
