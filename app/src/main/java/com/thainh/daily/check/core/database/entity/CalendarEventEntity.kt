package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // ANNIVERSARY, DEATH_ANNIVERSARY, BIRTHDAY, PERSONAL
    val dateType: String, // SOLAR, LUNAR
    val day: Int,
    val month: Int,
    val year: Int? = null,
    val isLeapMonth: Boolean = false,
    val repeatMode: String = "YEARLY", // NONE, YEARLY, MONTHLY
    val remindDaysBefore: Int = 1,
    val remindTime: String = "08:00",
    val colorHex: String = "#E53935",
    val note: String = "",
    val enabled: Boolean = true
)
