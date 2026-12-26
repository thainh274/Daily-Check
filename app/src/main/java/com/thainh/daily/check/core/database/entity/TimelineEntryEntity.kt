package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "timeline_entries")
data class TimelineEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // yyyy-MM-dd
    val startTime: String, // HH:mm
    val endTime: String? = null,
    val title: String,
    val category: String = "PERSONAL", // WORK, STUDY, HEALTH, PERSONAL
    val isDone: Boolean = false,
    val note: String = ""
)
