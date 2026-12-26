package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attendances",
    indices = [Index(value = ["date"], unique = true)]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // yyyy-MM-dd
    val checkIn: String? = null, // HH:mm
    val checkOut: String? = null, // HH:mm
    val dayType: String = "WORK", // WORK, PAID_LEAVE, UNPAID_LEAVE, HOLIDAY, OFF
    val otMinutes: Int = 0,
    val otType: String = "WEEKDAY", // WEEKDAY, WEEKEND, HOLIDAY
    val note: String = ""
)
