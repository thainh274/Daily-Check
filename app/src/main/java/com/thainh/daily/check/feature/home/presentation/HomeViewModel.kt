package com.thainh.daily.check.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.datastore.AppSettings
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.lunar.LunarDate
import com.thainh.daily.check.core.lunar.VietnameseHoliday
import com.thainh.daily.check.core.lunar.VietnameseHolidays
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import com.thainh.daily.check.feature.life.domain.model.TransactionType
import com.thainh.daily.check.feature.life.domain.model.UnifiedTimelineItem
import com.thainh.daily.check.feature.life.domain.repository.LifeRepository
import com.thainh.daily.check.feature.life.domain.usecase.BuildDailyTimelineUseCase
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
import java.time.LocalTime
import javax.inject.Inject

data class HomeUiState(
    val today: LocalDate = LocalDate.now(),
    val lunarDate: LunarDate = LunarCalendarEngine.solarToLunar(LocalDate.now()),
    val canChiYear: String = LunarCalendarEngine.canChiYear(LunarCalendarEngine.solarToLunar(LocalDate.now()).year),
    val nextHoliday: Pair<VietnameseHoliday, Long>? = null,
    val todayAttendance: AttendanceRecord? = null,
    val todayTimeline: List<UnifiedTimelineItem> = emptyList(),
    val todaySpend: Long = 0L,
    val tasksDone: Int = 0,
    val tasksTotal: Int = 0,
    val activeInterviews: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val companyRepository: CompanyRepository,
    private val lifeRepository: LifeRepository,
    private val calendarRepository: CalendarRepository,
    private val jobRepository: JobRepository,
    private val settingsDataStore: SettingsDataStore,
    private val buildDailyTimeline: BuildDailyTimelineUseCase
) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HomeUiState> = _today.flatMapLatest { today ->
        val lifeFlow = combine(
            lifeRepository.observeTimelineByDate(today),
            lifeRepository.observeSchedulesByDay(today.dayOfWeek.value),
            lifeRepository.observeTransactionsByDate(today)
        ) { tl, sched, txs -> Triple(tl, sched, txs) }

        val companyFlow = combine(
            companyRepository.observeAttendanceForDate(today),
            companyRepository.observeCompanyEventsByDate(today),
            companyRepository.observeTasks()
        ) { att, coEvs, tasks -> Triple(att, coEvs, tasks) }

        val extraFlow = combine(
            jobRepository.observeJobsWithDetails(),
            jobRepository.observeRoundsByDate(today),
            calendarRepository.observeEvents(),
            settingsDataStore.settingsFlow
        ) { jobs, todayRounds, calEvs, settings ->
            ExtraBundle(jobs, todayRounds, calEvs, settings)
        }

        combine(lifeFlow, companyFlow, extraFlow) { life, comp, extra ->
            val (manualTl, scheds, todayTxs) = life
            val (att, coEvs, allTasks) = comp
            val todayTasks = allTasks.filter { it.dueDate == today }
            val timeline = buildDailyTimeline(
                date = today,
                manualEntries = manualTl,
                schedulesForDay = scheds,
                attendance = att,
                companyEvents = coEvs,
                tasks = todayTasks,
                interviewRounds = extra.todayRounds,
                calendarEvents = extra.calEvents
            )
            val lunar = LunarCalendarEngine.solarToLunar(today)
            val nextHol = VietnameseHolidays.getNextHoliday(
                fromDate = today,
                showSolar = extra.settings.showSolarHolidays,
                showLunar = extra.settings.showLunarHolidays
            )
            val spendToday = todayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val activeJobs = extra.jobs.count {
                it.status == JobStatus.INTERVIEWING || it.status == JobStatus.WAITING_RESULT || it.status == JobStatus.OFFERED
            }

            HomeUiState(
                today = today,
                lunarDate = lunar,
                canChiYear = LunarCalendarEngine.canChiYear(lunar.year),
                nextHoliday = nextHol,
                todayAttendance = att,
                todayTimeline = timeline,
                todaySpend = spendToday,
                tasksDone = allTasks.count { it.status == TaskStatus.DONE },
                tasksTotal = allTasks.size,
                activeInterviews = activeJobs
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun refreshToday(nowDate: LocalDate = LocalDate.now()) {
        if (_today.value != nowDate) {
            _today.value = nowDate
        }
    }

    fun quickCheckIn() {
        viewModelScope.launch {
            val nowDate = LocalDate.now()
            refreshToday(nowDate)
            companyRepository.quickCheckIn(nowDate, Formatters.formatTime(LocalTime.now()))
        }
    }

    fun quickCheckOut() {
        viewModelScope.launch {
            val nowDate = LocalDate.now()
            refreshToday(nowDate)
            val shift = settingsDataStore.getSettingsOnce().workShift
            companyRepository.quickCheckOut(
                date = nowDate,
                time = Formatters.formatTime(LocalTime.now()),
                standardWorkMinutes = shift.standardWorkMinutesPerDay(),
                lunchBreakMinutes = shift.lunchBreakMinutes,
                isNightShift = shift.isNightShift()
            )
        }
    }

    fun toggleTimelineDone(id: Long, isDone: Boolean) {
        viewModelScope.launch { lifeRepository.toggleTimelineDone(id, isDone) }
    }

    private data class ExtraBundle(
        val jobs: List<JobApplication>,
        val todayRounds: List<Pair<String, InterviewRound>>,
        val calEvents: List<CalendarEvent>,
        val settings: AppSettings
    )
}
