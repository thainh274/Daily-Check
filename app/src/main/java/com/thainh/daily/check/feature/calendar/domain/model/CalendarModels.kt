package com.thainh.daily.check.feature.calendar.domain.model

import java.time.LocalDate

enum class CalendarEventType(val key: String) {
    ANNIVERSARY("ANNIVERSARY"),
    DEATH_ANNIVERSARY("DEATH_ANNIVERSARY"),
    BIRTHDAY("BIRTHDAY"),
    PERSONAL("PERSONAL");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: PERSONAL
    }
}

enum class CalendarDateType(val key: String) {
    SOLAR("SOLAR"),
    LUNAR("LUNAR");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: SOLAR
    }
}

enum class RepeatMode(val key: String) {
    NONE("NONE"),
    YEARLY("YEARLY"),
    MONTHLY("MONTHLY");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: YEARLY
    }
}

data class CalendarEvent(
    val id: Long = 0,
    val title: String,
    val type: CalendarEventType,
    val dateType: CalendarDateType,
    val day: Int,
    val month: Int,
    val year: Int? = null,
    val isLeapMonth: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.YEARLY,
    val remindDaysBefore: Int = 1,
    val remindTime: String = "08:00",
    val colorHex: String = "#E53935",
    val note: String = "",
    val enabled: Boolean = true
)

data class CalendarDayDisplayItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val colorHex: String,
    val editableEvent: CalendarEvent? = null,
    val isHoliday: Boolean = false
)

data class SelectedDaySummary(
    val solarDate: LocalDate,
    val lunarDay: Int,
    val lunarMonth: Int,
    val lunarYear: Int,
    val isLeapMonth: Boolean,
    val canChiYear: String,
    val canChiMonth: String,
    val canChiDay: String,
    val solarTerm: String,
    val auspiciousHours: String,
    val events: List<CalendarDayDisplayItem>
)
