package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "salary_adjustments")
data class SalaryAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String, // yyyy-MM
    val type: String, // BONUS, DEDUCTION
    val title: String,
    val amount: Long,
    val note: String = ""
)
