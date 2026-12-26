package com.thainh.daily.check.feature.life.domain.usecase

import com.thainh.daily.check.core.database.DatabaseSeeder
import com.thainh.daily.check.core.datastore.AppSettings
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDateType
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEventType
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.calendar.domain.usecase.MatchCalendarEventOnDateUseCase
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.home.presentation.HomeViewModel
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import com.thainh.daily.check.feature.life.domain.model.BudgetAlertLevel
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.ScheduleKind
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import com.thainh.daily.check.feature.life.domain.model.TimelineSource
import com.thainh.daily.check.feature.life.domain.model.TransactionType
import com.thainh.daily.check.feature.life.domain.repository.LifeRepository
import com.thainh.daily.check.feature.life.presentation.LifeViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DailyTimelineAndBudgetTest {

    private val testDispatcher = StandardTestDispatcher()
    private val matchCal = MatchCalendarEventOnDateUseCase()
    private val buildTimeline = BuildDailyTimelineUseCase(matchCal)
    private val expenseSummary = ComputeMonthlyExpenseSummaryUseCase()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun unifiedTimeline_handlesEmptyAndMergesAll8SourcesChronologically() {
        val date = LocalDate.of(2026, 2, 17) // Mùng 1 Tết Bính Ngọ
        assertTrue(
            buildTimeline(date, emptyList(), emptyList(), null, emptyList(), emptyList(), emptyList(), emptyList()).isEmpty()
        )

        val items = buildTimeline(
            date = date,
            manualEntries = listOf(TimelineEntry(id = 1, date = date, startTime = "07:00", title = "Chạy bộ")),
            schedulesForDay = listOf(ScheduleItem(id = 2, kind = ScheduleKind.CLASS, title = "IELTS", dayOfWeek = 2, startTime = "19:00", endTime = "21:00")),
            attendance = AttendanceRecord(date = date, checkIn = "08:25", checkOut = "17:35"),
            companyEvents = listOf(CompanyEvent(id = 3, title = "All-hands", date = date, startTime = "10:00")),
            tasks = listOf(CompanyTask(id = 4, title = "Báo cáo không có giờ", dueDate = date, dueTime = null)),
            interviewRounds = listOf("FPT" to InterviewRound(id = 5, jobId = 1, roundName = "Tech", scheduledDate = date, scheduledTime = "14:00")),
            calendarEvents = listOf(
                CalendarEvent(
                    id = 6, title = "Giỗ tổ", type = CalendarEventType.DEATH_ANNIVERSARY,
                    dateType = CalendarDateType.LUNAR, day = 1, month = 1, remindTime = "06:30"
                )
            )
        )

        assertEquals(8, items.size)
        assertEquals(listOf("06:30", "07:00", "08:25", "10:00", "14:00", "17:00", "17:35", "19:00"), items.map { it.startTime })
        assertEquals(TimelineSource.CALENDAR, items.first().source)
        assertEquals(TimelineSource.CLASS, items.last().source)
    }

    @Test
    fun expenseBudgetAlerts_coverZeroBoundary79_80_99_100AndHugeBillions() {
        // Null / zero budget -> NONE, 0%
        val baseTx = ExpenseTransaction(id = 1, type = TransactionType.EXPENSE, amount = 7_900_000L, categoryId = 1, categoryName = "Ăn", date = LocalDate.now(), time = "12:00")
        assertEquals(BudgetAlertLevel.NONE, expenseSummary(listOf(baseTx), null).budgetAlert)
        assertEquals(0, expenseSummary(listOf(baseTx), 0L).budgetPercent)

        // 79% -> NONE
        assertEquals(BudgetAlertLevel.NONE, expenseSummary(listOf(baseTx), 10_000_000L).budgetAlert)
        // Exact 80% -> WARNING_80
        val tx80 = baseTx.copy(amount = 8_000_000L)
        assertEquals(BudgetAlertLevel.WARNING_80, expenseSummary(listOf(tx80), 10_000_000L).budgetAlert)
        // 99% -> WARNING_80
        val tx99 = baseTx.copy(amount = 9_900_000L)
        assertEquals(BudgetAlertLevel.WARNING_80, expenseSummary(listOf(tx99), 10_000_000L).budgetAlert)
        // Exact 100% -> EXCEEDED_100
        val tx100 = baseTx.copy(amount = 10_000_000L)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, expenseSummary(listOf(tx100), 10_000_000L).budgetAlert)

        // Multi-billion VND values do not overflow
        val bigTx = baseTx.copy(amount = 12_000_000_000L)
        val bigSummary = expenseSummary(listOf(bigTx), 10_000_000_000L)
        assertEquals(120, bigSummary.budgetPercent)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, bigSummary.budgetAlert)
        assertEquals(-12_000_000_000L, bigSummary.balance)
    }

    @Test
    fun lifeViewModel_seedsDefaultsFiltersSchedulesByDayAndShiftsTimeline() = runTest {
        val lifeRepo = mockk<LifeRepository>(relaxed = true)
        val coRepo = mockk<CompanyRepository>(relaxed = true)
        val calRepo = mockk<CalendarRepository>(relaxed = true)
        val jobRepo = mockk<JobRepository>(relaxed = true)
        val seeder = mockk<DatabaseSeeder>(relaxed = true)

        every { lifeRepo.observeSchedules() } returns flowOf(
            listOf(
                ScheduleItem(id = 1, kind = ScheduleKind.CLASS, title = "Toán", dayOfWeek = 1, startTime = "08:00", endTime = "10:00"),
                ScheduleItem(id = 2, kind = ScheduleKind.WORK, title = "Part-time", dayOfWeek = 6, startTime = "14:00", endTime = "18:00")
            )
        )
        every { lifeRepo.observeTimelineByDate(any()) } returns flowOf(emptyList())
        every { lifeRepo.observeSchedulesByDay(any()) } returns flowOf(emptyList())
        every { lifeRepo.observeTransactionsByMonth(any()) } returns flowOf(emptyList())
        every { lifeRepo.observeMonthlyBudget(any()) } returns flowOf(null)
        every { lifeRepo.observeCategories() } returns flowOf(emptyList())
        every { coRepo.observeAttendanceForDate(any()) } returns flowOf(null)
        every { coRepo.observeCompanyEventsByDate(any()) } returns flowOf(emptyList())
        every { coRepo.observeTasksByDate(any()) } returns flowOf(emptyList())
        every { jobRepo.observeRoundsByDate(any()) } returns flowOf(emptyList())
        every { calRepo.observeEvents() } returns flowOf(emptyList())

        val vm = LifeViewModel(lifeRepo, coRepo, calRepo, jobRepo, buildTimeline, expenseSummary, seeder)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { vm.filteredSchedules.collect() }
        advanceUntilIdle()

        coVerify { seeder.seedDefaultsIfNeeded() }
        assertEquals(2, vm.filteredSchedules.value.size)

        vm.selectDayOfWeek(6)
        advanceUntilIdle()
        assertEquals(1, vm.filteredSchedules.value.size)
        assertEquals("Part-time", vm.filteredSchedules.value.first().title)

        val today = LocalDate.now()
        vm.shiftTimelineDate(2)
        assertEquals(today.plusDays(2), vm.selectedTimelineDate.value)
        vm.resetTimelineToday()
        assertEquals(today, vm.selectedTimelineDate.value)

        job.cancel()
    }

    @Test
    fun homeViewModel_aggregatesKpisAndRefreshesAcrossMidnight() = runTest {
        val coRepo = mockk<CompanyRepository>(relaxed = true)
        val lifeRepo = mockk<LifeRepository>(relaxed = true)
        val calRepo = mockk<CalendarRepository>(relaxed = true)
        val jobRepo = mockk<JobRepository>(relaxed = true)
        val settingsStore = mockk<SettingsDataStore>(relaxed = true)

        val d1 = LocalDate.of(2026, 12, 26)
        val d2 = LocalDate.of(2026, 12, 27)

        every { lifeRepo.observeTimelineByDate(any()) } returns flowOf(emptyList())
        every { lifeRepo.observeSchedulesByDay(any()) } returns flowOf(emptyList())
        every { lifeRepo.observeTransactionsByDate(any()) } returns flowOf(
            listOf(ExpenseTransaction(id = 1, type = TransactionType.EXPENSE, amount = 150_000L, categoryId = 1, date = d1, time = "12:00"))
        )
        every { coRepo.observeAttendanceForDate(any()) } returns flowOf(null)
        every { coRepo.observeCompanyEventsByDate(any()) } returns flowOf(emptyList())
        every { coRepo.observeTasks() } returns flowOf(
            listOf(
                CompanyTask(id = 1, title = "T1", status = TaskStatus.DONE),
                CompanyTask(id = 2, title = "T2", status = TaskStatus.TODO)
            )
        )
        every { jobRepo.observeJobsWithDetails() } returns flowOf(
            listOf(
                JobApplication(id = 1, company = "A", position = "Dev", status = JobStatus.INTERVIEWING),
                JobApplication(id = 2, company = "B", position = "Dev", status = JobStatus.FAILED),
                JobApplication(id = 3, company = "C", position = "Dev", status = JobStatus.OFFERED)
            )
        )
        every { jobRepo.observeRoundsByDate(any()) } returns flowOf(emptyList())
        every { calRepo.observeEvents() } returns flowOf(emptyList())
        every { settingsStore.settingsFlow } returns flowOf(AppSettings())

        val vm = HomeViewModel(coRepo, lifeRepo, calRepo, jobRepo, settingsStore, buildTimeline)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.refreshToday(d1)
        advanceUntilIdle()
        assertEquals(d1, vm.uiState.value.today)
        assertEquals(150_000L, vm.uiState.value.todaySpend)
        assertEquals(1, vm.uiState.value.tasksDone)
        assertEquals(2, vm.uiState.value.tasksTotal)
        assertEquals(2, vm.uiState.value.activeInterviews)

        // Midnight rollover updates today state cleanly
        vm.refreshToday(d2)
        advanceUntilIdle()
        assertEquals(d2, vm.uiState.value.today)

        job.cancel()
    }
}
