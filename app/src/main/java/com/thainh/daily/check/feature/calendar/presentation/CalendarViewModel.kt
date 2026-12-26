package com.thainh.daily.check.feature.calendar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.lunar.VietnameseHolidays
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.SelectedDaySummary
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.calendar.domain.usecase.BuildSelectedDaySummaryUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.DeleteCalendarEventUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.MatchCalendarEventOnDateUseCase
import com.thainh.daily.check.feature.calendar.domain.usecase.SaveCalendarEventUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val events: List<CalendarEvent> = emptyList(),
    val showSolarHolidays: Boolean = true,
    val showLunarHolidays: Boolean = true,
    val selectedSummary: SelectedDaySummary? = null
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    calendarRepository: CalendarRepository,
    settingsDataStore: SettingsDataStore,
    private val buildSummary: BuildSelectedDaySummaryUseCase,
    private val matchEvent: MatchCalendarEventOnDateUseCase,
    private val saveCalendarEvent: SaveCalendarEventUseCase,
    private val deleteCalendarEvent: DeleteCalendarEventUseCase
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _visibleMonth = MutableStateFlow(YearMonth.now())

    val uiState: StateFlow<CalendarUiState> = combine(
        _selectedDate,
        _visibleMonth,
        calendarRepository.observeEvents(),
        settingsDataStore.settingsFlow
    ) { selectedDate, visibleMonth, events, settings ->
        CalendarUiState(
            selectedDate = selectedDate,
            visibleMonth = visibleMonth,
            events = events,
            showSolarHolidays = settings.showSolarHolidays,
            showLunarHolidays = settings.showLunarHolidays,
            selectedSummary = buildSummary(
                date = selectedDate,
                events = events,
                showSolarHolidays = settings.showSolarHolidays,
                showLunarHolidays = settings.showLunarHolidays
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _visibleMonth.value = YearMonth.from(date)
    }

    fun onMonthScrolled(month: YearMonth) {
        _visibleMonth.value = month
    }

    fun hasHolidayOn(date: LocalDate): Boolean {
        val st = uiState.value
        return VietnameseHolidays.getHolidaysOn(date, st.showSolarHolidays, st.showLunarHolidays).isNotEmpty()
    }

    fun hasUserEventOn(date: LocalDate): Boolean {
        return uiState.value.events.any { matchEvent(it, date) }
    }

    fun saveEvent(event: CalendarEvent) {
        viewModelScope.launch { saveCalendarEvent(event) }
    }

    fun deleteEvent(id: Long) {
        viewModelScope.launch { deleteCalendarEvent(id) }
    }
}
