package com.thainh.daily.check.feature.calendar

import com.thainh.daily.check.core.database.entity.CalendarEventEntity
import com.thainh.daily.check.core.datastore.AppSettings
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDateType
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEventType
import com.thainh.daily.check.feature.calendar.domain.model.RepeatMode
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.calendar.domain.usecase.BuildSelectedDaySummaryUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.DeleteCalendarEventUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.MatchCalendarEventOnDateUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.SaveCalendarEventUseCase
import com.thainh.daily.check.feature.calendar.presentation.CalendarViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarFeatureTest {

    private val testDispatcher = StandardTestDispatcher()
    private val matcher = MatchCalendarEventOnDateUseCase()
    private val summaryBuilder = BuildSelectedDaySummaryUseCase(matcher)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun solarFeb29Birthday_matchesFeb29InLeapYearAndFeb28InNonLeapYear() {
        val birthday = CalendarEvent(
            id = 1,
            title = "Sinh nhật 29/2",
            type = CalendarEventType.BIRTHDAY,
            dateType = CalendarDateType.SOLAR,
            day = 29,
            month = 2,
            repeatMode = RepeatMode.YEARLY
        )
        assertTrue(matcher(birthday, LocalDate.of(2024, 2, 29)))
        assertFalse(matcher(birthday, LocalDate.of(2024, 2, 28)))
        assertTrue(matcher(birthday, LocalDate.of(2026, 2, 28)))
    }

    @Test
    fun lunarLeapAndShortMonthEvents_matchAccuratelyWithoutDoubling() {
        // Regular 15/6 lunar event in 2025 (which has BOTH 15/6 regular AND 15/6 leap)
        val regularJune15 = CalendarEvent(
            id = 2,
            title = "Giỗ 15/6 thường",
            type = CalendarEventType.DEATH_ANNIVERSARY,
            dateType = CalendarDateType.LUNAR,
            day = 15,
            month = 6,
            isLeapMonth = false,
            repeatMode = RepeatMode.YEARLY
        )
        val solarRegular2025 = LunarCalendarEngine.lunarToSolar(15, 6, 2025, false)!!
        val solarLeap2025 = LunarCalendarEngine.lunarToSolar(15, 6, 2025, true)!!
        assertTrue(matcher(regularJune15, solarRegular2025))
        assertFalse("Regular event must NOT fire on leap month", matcher(regularJune15, solarLeap2025))

        // Leap 15/6N event: fires ONLY on leap 6 in 2025, and falls back to regular 6 in 2026
        val leapJune15 = regularJune15.copy(id = 3, isLeapMonth = true)
        assertFalse("Leap event must NOT double-fire on regular month in leap year", matcher(leapJune15, solarRegular2025))
        assertTrue(matcher(leapJune15, solarLeap2025))
        val solarRegular2026 = LunarCalendarEngine.lunarToSolar(15, 6, 2026, false)!!
        assertTrue("Leap event falls back to regular month in non-leap year", matcher(leapJune15, solarRegular2026))

        // Day 30 Chạp memorial day: matches 29 Chạp in short-month year 2026 (16/02/2026) and 30 Chạp in 2024 (09/02/2024)
        val day30Memorial = CalendarEvent(
            id = 4,
            title = "Giỗ 30 Tết",
            type = CalendarEventType.DEATH_ANNIVERSARY,
            dateType = CalendarDateType.LUNAR,
            day = 30,
            month = 12,
            repeatMode = RepeatMode.YEARLY
        )
        assertTrue(matcher(day30Memorial, LocalDate.of(2024, 2, 9)))
        assertTrue(matcher(day30Memorial, LocalDate.of(2026, 2, 16)))
        assertFalse(matcher(day30Memorial, LocalDate.of(2026, 2, 15)))
    }

    @Test
    fun oneTimeEvent_matchesOnlyExactYear() {
        val oneTime = CalendarEvent(
            id = 5,
            title = "Họp lớp 2026",
            type = CalendarEventType.PERSONAL,
            dateType = CalendarDateType.SOLAR,
            day = 10,
            month = 10,
            year = 2026,
            repeatMode = RepeatMode.NONE
        )
        assertTrue(matcher(oneTime, LocalDate.of(2026, 10, 10)))
        assertFalse(matcher(oneTime, LocalDate.of(2027, 10, 10)))
    }

    @Test
    fun reminderScheduler_handlesYearlyMonthlyAndPastOneTimeEvents() {
        // Monthly solar on day 31 in Feb 2026 -> clamps to Feb 28
        val monthlySolar = CalendarEventEntity(
            id = 10, title = "Trả tiền nhà", type = "PERSONAL", dateType = "SOLAR",
            day = 31, month = 1, repeatMode = "MONTHLY", remindDaysBefore = 0, remindTime = "09:00"
        )
        val triggerSolar = ReminderScheduler.computeNextCalendarTrigger(
            monthlySolar, LocalDateTime.of(2026, 2, 1, 10, 0)
        )
        assertEquals(LocalDateTime.of(2026, 2, 28, 9, 0), triggerSolar)

        // Monthly lunar on day 15 (Rằm hằng tháng)
        val monthlyLunar = CalendarEventEntity(
            id = 11, title = "Rằm", type = "PERSONAL", dateType = "LUNAR",
            day = 15, month = 1, repeatMode = "MONTHLY", remindDaysBefore = 1, remindTime = "08:00"
        )
        val triggerLunar = ReminderScheduler.computeNextCalendarTrigger(
            monthlyLunar, LocalDateTime.of(2026, 2, 20, 8, 0)
        )
        assertNotNull(triggerLunar)
        // 15/1 Lunar 2026 = 03/03/2026, remind 1 day before = 02/03/2026 08:00
        assertEquals(LocalDateTime.of(2026, 3, 2, 8, 0), triggerLunar)

        // Past one-time event returns null
        val pastEvent = CalendarEventEntity(
            id = 12, title = "Old", type = "PERSONAL", dateType = "SOLAR",
            day = 1, month = 1, year = 2025, repeatMode = "NONE", remindDaysBefore = 0, remindTime = "08:00"
        )
        assertNull(ReminderScheduler.computeNextCalendarTrigger(pastEvent, LocalDateTime.of(2026, 1, 1, 8, 0)))

        // Workday finder with zero mask defaults to Mon-Fri
        assertEquals(LocalDate.of(2026, 12, 28), ReminderScheduler.findNextWorkDay(LocalDate.of(2026, 12, 26), 0))
    }

    @Test
    fun calendarViewModel_selectsDateAndDelegatesCrud() = runTest {
        val eventsFlow = MutableStateFlow(
            listOf(
                CalendarEvent(
                    id = 1, title = "Kỷ niệm cưới", type = CalendarEventType.ANNIVERSARY,
                    dateType = CalendarDateType.SOLAR, day = 26, month = 12
                )
            )
        )
        val settingsFlow = MutableStateFlow(AppSettings())
        val repo = mockk<CalendarRepository>(relaxed = true)
        every { repo.observeEvents() } returns eventsFlow
        val settingsStore = mockk<SettingsDataStore>()
        every { settingsStore.settingsFlow } returns settingsFlow

        val vm = CalendarViewModel(
            calendarRepository = repo,
            settingsDataStore = settingsStore,
            buildSummary = summaryBuilder,
            matchEvent = matcher,
            saveCalendarEvent = SaveCalendarEventUseCase(repo),
            deleteCalendarEvent = DeleteCalendarEventUseCase(repo)
        )

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        vm.selectDate(LocalDate.of(2026, 12, 26))
        advanceUntilIdle()

        assertTrue(vm.hasUserEventOn(LocalDate.of(2026, 12, 26)))
        assertTrue(vm.hasHolidayOn(LocalDate.of(2026, 9, 2)))
        assertEquals(1, vm.uiState.value.selectedSummary?.events?.size)

        vm.deleteEvent(1L)
        advanceUntilIdle()
        coVerify { repo.deleteEvent(1L) }

        collectJob.cancel()
    }
}
