package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val priority: String = "MEDIUM", // LOW, MEDIUM, HIGH
    val dueDate: String? = null, // yyyy-MM-dd
    val dueTime: String? = null, // HH:mm
    val status: String = "TODO", // TODO, DOING, DONE
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
