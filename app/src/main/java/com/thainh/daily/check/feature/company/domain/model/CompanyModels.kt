package com.thainh.daily.check.feature.company.domain.model

import java.time.LocalDate

enum class AttendanceDayType(val key: String) {
    WORK("WORK"),
    PAID_LEAVE("PAID_LEAVE"),
    UNPAID_LEAVE("UNPAID_LEAVE"),
    HOLIDAY("HOLIDAY"),
    OFF("OFF");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: WORK
    }
}

enum class OtType(val key: String) {
    WEEKDAY("WEEKDAY"),
    WEEKEND("WEEKEND"),
    HOLIDAY("HOLIDAY");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: WEEKDAY
    }
}

data class AttendanceRecord(
    val id: Long = 0,
    val date: LocalDate,
    val checkIn: String? = null,
    val checkOut: String? = null,
    val dayType: AttendanceDayType = AttendanceDayType.WORK,
    val otMinutes: Int = 0,
    val otType: OtType = OtType.WEEKDAY,
    val note: String = ""
)

data class MonthlyAttendanceStats(
    val workDays: Int = 0,
    val paidLeaveDays: Int = 0,
    val unpaidLeaveDays: Int = 0,
    val holidayDays: Int = 0,
    val totalOtMinutes: Int = 0,
    val lateCount: Int = 0,
    val totalWorkedMinutes: Int = 0
)

enum class AdjustmentType(val key: String) {
    BONUS("BONUS"),
    DEDUCTION("DEDUCTION");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: BONUS
    }
}

data class SalaryAdjustment(
    val id: Long = 0,
    val yearMonth: String,
    val type: AdjustmentType,
    val title: String,
    val amount: Long,
    val note: String = ""
)

data class SalaryBreakdown(
    val yearMonth: String,
    val paidWorkDays: Int,
    val standardWorkDays: Int,
    val workSalary: Long,
    val otSalary: Long,
    val otTaxExemptPart: Long,
    val taxableAllowance: Long,
    val taxExemptAllowance: Long,
    val totalBonus: Long,
    val grossSalary: Long,
    val insuranceBase: Long,
    val bhxh: Long,
    val bhyt: Long,
    val bhtn: Long,
    val totalInsurance: Long,
    val personalDeduction: Long,
    val dependentDeduction: Long,
    val taxableIncome: Long,
    val pitTax: Long,
    val otherDeductions: Long,
    val netSalary: Long
)

data class CompanyEvent(
    val id: Long = 0,
    val title: String,
    val date: LocalDate,
    val startTime: String,
    val endTime: String? = null,
    val location: String = "",
    val description: String = "",
    val remindMinutesBefore: Int = 30
)

enum class TaskPriority(val key: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

enum class TaskStatus(val key: String) {
    TODO("TODO"),
    DOING("DOING"),
    DONE("DONE");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: TODO
    }
}

data class CompanyTask(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDate: LocalDate? = null,
    val dueTime: String? = null,
    val status: TaskStatus = TaskStatus.TODO,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
