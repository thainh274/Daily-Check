package com.thainh.daily.check.feature.life.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.core.database.DatabaseSeeder
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import com.thainh.daily.check.feature.life.domain.model.ExpenseCategory
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.MonthlyExpenseSummary
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import com.thainh.daily.check.feature.life.domain.model.UnifiedTimelineItem
import com.thainh.daily.check.feature.life.domain.repository.LifeRepository
import com.thainh.daily.check.feature.life.domain.usecase.BuildDailyTimelineUseCase
import com.thainh.daily.check.feature.life.domain.usecase.ComputeMonthlyExpenseSummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class ExpenseUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val summary: MonthlyExpenseSummary = MonthlyExpenseSummary(),
    val transactions: List<ExpenseTransaction> = emptyList(),
    val categories: List<ExpenseCategory> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LifeViewModel @Inject constructor(
    private val lifeRepository: LifeRepository,
    private val companyRepository: CompanyRepository,
    private val calendarRepository: CalendarRepository,
    private val jobRepository: JobRepository,
    private val buildDailyTimeline: BuildDailyTimelineUseCase,
    private val computeExpenseSummary: ComputeMonthlyExpenseSummaryUseCase,
    private val databaseSeeder: DatabaseSeeder
) : ViewModel() {

    init {
        viewModelScope.launch { runCatching { databaseSeeder.seedDefaultsIfNeeded() } }
    }

    private val _selectedDayOfWeek = MutableStateFlow<Int?>(null) // null = all days
    private val _timelineDate = MutableStateFlow(LocalDate.now())
    private val _expenseMonth = MutableStateFlow(YearMonth.now())

    val selectedTimelineDate: StateFlow<LocalDate> = _timelineDate

    val filteredSchedules: StateFlow<List<ScheduleItem>> = combine(
        lifeRepository.observeSchedules(),
        _selectedDayOfWeek
    ) { all, day ->
        if (day == null) all else all.filter { it.dayOfWeek == day }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unifiedTimeline: StateFlow<List<UnifiedTimelineItem>> = _timelineDate.flatMapLatest { date ->
        val lifePart = combine(
            lifeRepository.observeTimelineByDate(date),
            lifeRepository.observeSchedulesByDay(date.dayOfWeek.value),
            companyRepository.observeAttendanceForDate(date)
        ) { manual, schedules, att -> Triple(manual, schedules, att) }

        val workPart = combine(
            companyRepository.observeCompanyEventsByDate(date),
            companyRepository.observeTasksByDate(date),
            jobRepository.observeRoundsByDate(date),
            calendarRepository.observeEvents()
        ) { coEvents, tasks, rounds, calEvents ->
            WorkDayBundle(coEvents, tasks, rounds, calEvents)
        }

        combine(lifePart, workPart) { (manual, schedules, att), work ->
            buildDailyTimeline(
                date = date,
                manualEntries = manual,
                schedulesForDay = schedules,
                attendance = att,
                companyEvents = work.coEvents,
                tasks = work.tasks,
                interviewRounds = work.rounds,
                calendarEvents = work.calEvents
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenseState: StateFlow<ExpenseUiState> = combine(
        _expenseMonth,
        _expenseMonth.flatMapLatest { lifeRepository.observeTransactionsByMonth(it) },
        _expenseMonth.flatMapLatest { lifeRepository.observeMonthlyBudget(it) },
        lifeRepository.observeCategories()
    ) { month, txs, budget, cats ->
        ExpenseUiState(
            selectedMonth = month,
            summary = computeExpenseSummary(txs, budget),
            transactions = txs,
            categories = cats
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpenseUiState())

    fun selectDayOfWeek(day: Int?) {
        _selectedDayOfWeek.value = day
    }

    fun saveSchedule(item: ScheduleItem) {
        viewModelScope.launch { lifeRepository.saveSchedule(item) }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch { lifeRepository.deleteSchedule(id) }
    }

    fun shiftTimelineDate(deltaDays: Long) {
        _timelineDate.value = _timelineDate.value.plusDays(deltaDays)
    }

    fun resetTimelineToday() {
        _timelineDate.value = LocalDate.now()
    }

    fun saveTimelineEntry(entry: TimelineEntry) {
        viewModelScope.launch { lifeRepository.saveTimeline(entry) }
    }

    fun toggleTimelineDone(id: Long, isDone: Boolean) {
        viewModelScope.launch { lifeRepository.toggleTimelineDone(id, isDone) }
    }

    fun deleteTimelineEntry(id: Long) {
        viewModelScope.launch { lifeRepository.deleteTimeline(id) }
    }

    fun changeExpenseMonth(delta: Long) {
        _expenseMonth.value = _expenseMonth.value.plusMonths(delta)
    }

    fun saveTransaction(tx: ExpenseTransaction) {
        viewModelScope.launch { lifeRepository.saveTransaction(tx) }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { lifeRepository.deleteTransaction(id) }
    }

    fun saveBudget(limit: Long) {
        viewModelScope.launch { lifeRepository.saveMonthlyBudget(_expenseMonth.value, limit) }
    }

    private data class WorkDayBundle(
        val coEvents: List<com.thainh.daily.check.feature.company.domain.model.CompanyEvent>,
        val tasks: List<com.thainh.daily.check.feature.company.domain.model.CompanyTask>,
        val rounds: List<Pair<String, com.thainh.daily.check.feature.job.domain.model.InterviewRound>>,
        val calEvents: List<com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent>
    )
}
