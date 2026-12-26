package com.thainh.daily.check.feature.life.domain.model

import java.time.LocalDate

enum class ScheduleKind(val key: String) {
    CLASS("CLASS"),
    WORK("WORK");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: CLASS
    }
}

data class ScheduleItem(
    val id: Long = 0,
    val kind: ScheduleKind,
    val title: String,
    val place: String = "",
    val person: String = "",
    val dayOfWeek: Int, // 1=Mon .. 7=Sun
    val startTime: String,
    val endTime: String,
    val colorHex: String = "#10B981",
    val remindMinutesBefore: Int = 15,
    val hourlyRate: Long = 0L
)

data class TimelineEntry(
    val id: Long = 0,
    val date: LocalDate,
    val startTime: String,
    val endTime: String? = null,
    val title: String,
    val category: String = "PERSONAL",
    val isDone: Boolean = false,
    val note: String = ""
)

enum class TimelineSource(val label: String, val colorHex: String) {
    MANUAL("Cá nhân", "#4F46E5"),
    CLASS("Lịch học", "#0EA5E9"),
    WORK("Lịch làm", "#10B981"),
    ATTENDANCE("Chấm công", "#1E88E5"),
    COMPANY_EVENT("Công ty", "#2563EB"),
    TASK("Việc cần làm", "#7C3AED"),
    INTERVIEW("Phỏng vấn", "#F59E0B"),
    CALENDAR("Lịch / Giỗ", "#E53935")
}

data class UnifiedTimelineItem(
    val key: String,
    val startTime: String,
    val endTime: String? = null,
    val title: String,
    val subtitle: String,
    val source: TimelineSource,
    val isDone: Boolean = false,
    val editableEntry: TimelineEntry? = null
)

enum class TransactionType(val key: String) {
    INCOME("INCOME"),
    EXPENSE("EXPENSE");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: EXPENSE
    }
}

data class ExpenseCategory(
    val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorHex: String,
    val type: TransactionType,
    val isDefault: Boolean = false
)

data class ExpenseTransaction(
    val id: Long = 0,
    val type: TransactionType,
    val amount: Long,
    val categoryId: Long,
    val categoryName: String = "",
    val categoryColorHex: String = "#64748B",
    val date: LocalDate,
    val time: String,
    val note: String = ""
)

enum class BudgetAlertLevel { NONE, WARNING_80, EXCEEDED_100 }

data class MonthlyExpenseSummary(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val balance: Long = 0L,
    val budgetLimit: Long = 0L,
    val budgetPercent: Int = 0,
    val budgetAlert: BudgetAlertLevel = BudgetAlertLevel.NONE,
    val byCategory: List<CategorySpend> = emptyList()
)

data class CategorySpend(
    val categoryName: String,
    val colorHex: String,
    val amount: Long
)
