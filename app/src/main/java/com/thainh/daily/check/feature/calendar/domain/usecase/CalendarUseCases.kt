package com.thainh.daily.check.feature.calendar.domain.usecase

import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.lunar.VietnameseHolidays
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDateType
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDayDisplayItem
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEventType
import com.thainh.daily.check.feature.calendar.domain.model.RepeatMode
import com.thainh.daily.check.feature.calendar.domain.model.SelectedDaySummary
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import java.time.LocalDate
import javax.inject.Inject

class MatchCalendarEventOnDateUseCase @Inject constructor() {
    operator fun invoke(event: CalendarEvent, date: LocalDate): Boolean {
        return when (event.dateType) {
            CalendarDateType.SOLAR -> {
                val monthMaxDay = date.lengthOfMonth()
                val effectiveDay = event.day.coerceAtMost(monthMaxDay)
                when (event.repeatMode) {
                    RepeatMode.YEARLY -> effectiveDay == date.dayOfMonth && event.month == date.monthValue
                    RepeatMode.MONTHLY -> effectiveDay == date.dayOfMonth
                    RepeatMode.NONE -> effectiveDay == date.dayOfMonth &&
                        event.month == date.monthValue &&
                        (event.year == null || event.year == date.year)
                }
            }
            CalendarDateType.LUNAR -> {
                val lunar = LunarCalendarEngine.solarToLunar(date)
                val tomorrowLunar = LunarCalendarEngine.solarToLunar(date.plusDays(1))
                val isLastDayOfShortLunarMonth = lunar.day == 29 && tomorrowLunar.day == 1
                val dayMatches = (event.day == lunar.day) || (event.day >= 30 && isLastDayOfShortLunarMonth)
                if (!dayMatches) return false

                val monthMatches = when {
                    event.repeatMode == RepeatMode.MONTHLY -> true
                    event.month != lunar.month -> false
                    !event.isLeapMonth -> !lunar.isLeapMonth
                    else -> {
                        // Event is for a leap month: if this lunar year has that leap month, match ONLY the leap month;
                        // otherwise fall back to the regular month of that number.
                        val resolved = LunarCalendarEngine.lunarToSolar(
                            lunarDay = event.day.coerceAtMost(30),
                            lunarMonth = event.month,
                            lunarYear = lunar.year,
                            lunarLeap = true
                        )
                        val resolvedLunar = resolved?.let { LunarCalendarEngine.solarToLunar(it) }
                        if (resolvedLunar != null && resolvedLunar.isLeapMonth && resolvedLunar.month == event.month) {
                            lunar.isLeapMonth
                        } else {
                            !lunar.isLeapMonth
                        }
                    }
                }
                if (!monthMatches) return false

                when (event.repeatMode) {
                    RepeatMode.YEARLY, RepeatMode.MONTHLY -> true
                    RepeatMode.NONE -> event.year == null || event.year == lunar.year
                }
            }
        }
    }
}

class BuildSelectedDaySummaryUseCase @Inject constructor(
    private val matchEvent: MatchCalendarEventOnDateUseCase
) {
    operator fun invoke(
        date: LocalDate,
        events: List<CalendarEvent>,
        showSolarHolidays: Boolean,
        showLunarHolidays: Boolean
    ): SelectedDaySummary {
        val lunar = LunarCalendarEngine.solarToLunar(date)
        val displayItems = mutableListOf<CalendarDayDisplayItem>()

        VietnameseHolidays.getHolidaysOn(date, showSolarHolidays, showLunarHolidays).forEach { h ->
            displayItems.add(
                CalendarDayDisplayItem(
                    id = "holiday_${h.name}",
                    title = h.name,
                    subtitle = if (h.isLunar) "Âm lịch ${lunar.day}/${lunar.month}" else "Dương lịch ${date.dayOfMonth}/${date.monthValue}",
                    badgeText = if (h.isPublicHoliday) "Lễ lớn" else "Ngày lễ",
                    colorHex = "#E53935",
                    isHoliday = true
                )
            )
        }

        events.filter { matchEvent(it, date) }.forEach { ev ->
            val dateLabel = if (ev.dateType == CalendarDateType.LUNAR) {
                "Âm lịch ${ev.day}/${ev.month}"
            } else {
                "Dương lịch ${ev.day}/${ev.month}"
            }
            val badge = when (ev.type) {
                CalendarEventType.DEATH_ANNIVERSARY -> "Ngày giỗ"
                CalendarEventType.ANNIVERSARY -> "Kỷ niệm"
                CalendarEventType.BIRTHDAY -> "Sinh nhật"
                CalendarEventType.PERSONAL -> "Cá nhân"
            }
            val sub = buildString {
                append(dateLabel)
                append(" · 🔔 ")
                append(ev.remindTime)
                if (ev.note.isNotBlank()) {
                    append(" · ")
                    append(ev.note)
                }
            }
            displayItems.add(
                CalendarDayDisplayItem(
                    id = "event_${ev.id}",
                    title = ev.title,
                    subtitle = sub,
                    badgeText = badge,
                    colorHex = ev.colorHex,
                    editableEvent = ev
                )
            )
        }

        return SelectedDaySummary(
            solarDate = date,
            lunarDay = lunar.day,
            lunarMonth = lunar.month,
            lunarYear = lunar.year,
            isLeapMonth = lunar.isLeapMonth,
            canChiYear = LunarCalendarEngine.canChiYear(lunar.year),
            canChiMonth = LunarCalendarEngine.canChiMonth(lunar.month, lunar.year),
            canChiDay = LunarCalendarEngine.canChiDay(date),
            solarTerm = LunarCalendarEngine.solarTerm(date),
            auspiciousHours = LunarCalendarEngine.auspiciousHours(date).joinToString(" · "),
            events = displayItems
        )
    }
}

class SaveCalendarEventUseCase @Inject constructor(
    private val repository: CalendarRepository
) {
    suspend operator fun invoke(event: CalendarEvent): Long = repository.saveEvent(event)
}

class DeleteCalendarEventUseCase @Inject constructor(
    private val repository: CalendarRepository
) {
    suspend operator fun invoke(id: Long) = repository.deleteEvent(id)
}
