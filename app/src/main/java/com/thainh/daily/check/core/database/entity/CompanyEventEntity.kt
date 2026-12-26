package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "company_events")
data class CompanyEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val date: String, // yyyy-MM-dd
    val startTime: String, // HH:mm
    val endTime: String? = null,
    val location: String = "",
    val description: String = "",
    val remindMinutesBefore: Int = 30
)
