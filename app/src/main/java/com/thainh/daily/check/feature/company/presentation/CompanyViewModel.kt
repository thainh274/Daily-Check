package com.thainh.daily.check.feature.company.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.MonthlyAttendanceStats
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import com.thainh.daily.check.feature.company.domain.model.SalaryBreakdown
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.company.domain.usecase.CalculateSalaryUseCase
import com.thainh.daily.check.feature.company.domain.usecase.ComputeAttendanceStatsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

data class AttendanceUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val todayRecord: AttendanceRecord? = null,
    val records: List<AttendanceRecord> = emptyList(),
    val stats: MonthlyAttendanceStats = MonthlyAttendanceStats(),
    val shiftConfig: WorkShiftConfig = WorkShiftConfig()
)

data class SalaryUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val config: SalaryConfig = SalaryConfig(),
    val breakdown: SalaryBreakdown? = null,
    val adjustments: List<SalaryAdjustment> = emptyList(),
    val sixMonthHistory: List<Pair<YearMonth, Long>> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CompanyViewModel @Inject constructor(
    private val repository: CompanyRepository,
    private val settingsDataStore: SettingsDataStore,
    private val statsUseCase: ComputeAttendanceStatsUseCase,
    private val calculateSalary: CalculateSalaryUseCase
) : ViewModel() {

    private val _attendanceMonth = MutableStateFlow(YearMonth.now())
    private val _salaryMonth = MutableStateFlow(YearMonth.now())
    private val _taskFilter = MutableStateFlow<TaskStatus?>(null)
    private val _sixMonthHistory = MutableStateFlow<List<Pair<YearMonth, Long>>>(emptyList())
    private var historyJob: Job? = null

    val attendanceState: StateFlow<AttendanceUiState> = combine(
        _attendanceMonth,
        _attendanceMonth.flatMapLatest { repository.observeAttendance(it) },
        repository.observeAttendanceForDate(LocalDate.now()),
        settingsDataStore.settingsFlow
    ) { month, records, todayRecord, settings ->
        AttendanceUiState(
            selectedMonth = month,
            todayRecord = todayRecord,
            records = records,
            stats = statsUseCase(records, settings.workShift),
            shiftConfig = settings.workShift
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AttendanceUiState())

    val salaryState: StateFlow<SalaryUiState> = combine(
        _salaryMonth,
        _salaryMonth.flatMapLatest { repository.observeAttendance(it) },
        _salaryMonth.flatMapLatest { repository.observeAdjustments(it) },
        settingsDataStore.settingsFlow,
        _sixMonthHistory
    ) { month, records, adjustments, settings, history ->
        val breakdown = calculateSalary(
            yearMonth = month.toString(),
            config = settings.salaryConfig,
            records = records,
            adjustments = adjustments
        )
        SalaryUiState(
            selectedMonth = month,
            config = settings.salaryConfig,
            breakdown = breakdown,
            adjustments = adjustments,
            sixMonthHistory = history
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalaryUiState())

    val companyEvents: StateFlow<List<CompanyEvent>> = repository.observeCompanyEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredTasks: StateFlow<List<CompanyTask>> = combine(
        repository.observeTasks(),
        _taskFilter
    ) { tasks, filter ->
        if (filter == null) tasks else tasks.filter { it.status == filter }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshSixMonthHistory()
    }

    fun changeAttendanceMonth(delta: Long) {
        _attendanceMonth.value = _attendanceMonth.value.plusMonths(delta)
    }

    fun changeSalaryMonth(delta: Long) {
        _salaryMonth.value = _salaryMonth.value.plusMonths(delta)
        refreshSixMonthHistory()
    }

    fun quickCheckInNow() {
        viewModelScope.launch {
            repository.quickCheckIn(LocalDate.now(), Formatters.formatTime(LocalTime.now()))
            refreshSixMonthHistory()
        }
    }

    fun quickCheckOutNow() {
        viewModelScope.launch {
            val shift = settingsDataStore.getSettingsOnce().workShift
            repository.quickCheckOut(
                date = LocalDate.now(),
                time = Formatters.formatTime(LocalTime.now()),
                standardWorkMinutes = shift.standardWorkMinutesPerDay(),
                lunchBreakMinutes = shift.lunchBreakMinutes,
                isNightShift = shift.isNightShift()
            )
            refreshSixMonthHistory()
        }
    }

    fun saveAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            repository.saveAttendance(record)
            refreshSixMonthHistory()
        }
    }

    fun deleteAttendance(id: Long) {
        viewModelScope.launch {
            repository.deleteAttendance(id)
            refreshSixMonthHistory()
        }
    }

    fun computeLateMinutes(record: AttendanceRecord): Int =
        statsUseCase.isLate(record, attendanceState.value.shiftConfig)

    fun computeWorkedMinutes(record: AttendanceRecord): Int =
        statsUseCase.workedMinutes(record, attendanceState.value.shiftConfig)

    fun saveSalaryConfig(config: SalaryConfig) {
        viewModelScope.launch {
            settingsDataStore.saveSalaryConfig(config)
            refreshSixMonthHistory()
        }
    }

    fun addAdjustment(adjustment: SalaryAdjustment) {
        viewModelScope.launch {
            repository.addAdjustment(adjustment)
            refreshSixMonthHistory()
        }
    }

    fun deleteAdjustment(id: Long) {
        viewModelScope.launch {
            repository.deleteAdjustment(id)
            refreshSixMonthHistory()
        }
    }

    fun refreshSixMonthHistory() {
        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            val config = settingsDataStore.getSettingsOnce().salaryConfig
            val anchor = _salaryMonth.value
            val list = (5 downTo 0).map { offset ->
                val ym = anchor.minusMonths(offset.toLong())
                val att = repository.getAttendanceOnce(ym)
                val adj = repository.getAdjustmentsOnce(ym)
                val net = calculateSalary(ym.toString(), config, att, adj).netSalary
                ym to net
            }
            _sixMonthHistory.value = list
        }
    }

    fun saveCompanyEvent(event: CompanyEvent) {
        viewModelScope.launch { repository.saveCompanyEvent(event) }
    }

    fun deleteCompanyEvent(id: Long) {
        viewModelScope.launch { repository.deleteCompanyEvent(id) }
    }

    fun setTaskFilter(status: TaskStatus?) {
        _taskFilter.value = status
    }

    fun saveTask(task: CompanyTask) {
        viewModelScope.launch { repository.saveTask(task) }
    }

    fun toggleTaskDone(task: CompanyTask) {
        val nextStatus = if (task.status == TaskStatus.DONE) TaskStatus.TODO else TaskStatus.DONE
        val completedAt = if (nextStatus == TaskStatus.DONE) System.currentTimeMillis() else null
        viewModelScope.launch {
            repository.saveTask(task.copy(status = nextStatus, completedAt = completedAt))
        }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { repository.deleteTask(id) }
    }
}
