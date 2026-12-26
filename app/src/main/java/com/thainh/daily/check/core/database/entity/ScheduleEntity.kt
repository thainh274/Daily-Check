package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // CLASS, WORK
    val title: String,
    val place: String = "",
    val person: String = "",
    val dayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val startTime: String, // HH:mm
    val endTime: String, // HH:mm
    val fromDate: String? = null,
    val toDate: String? = null,
    val colorHex: String = "#10B981",
    val remindMinutesBefore: Int = 15,
    val hourlyRate: Long = 0L
)
