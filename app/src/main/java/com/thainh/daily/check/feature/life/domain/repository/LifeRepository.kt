package com.thainh.daily.check.feature.life.domain.repository

import com.thainh.daily.check.feature.life.domain.model.ExpenseCategory
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

interface LifeRepository {
    fun observeSchedules(): Flow<List<ScheduleItem>>
    fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ScheduleItem>>
    suspend fun saveSchedule(item: ScheduleItem): Long
    suspend fun deleteSchedule(id: Long)

    fun observeTimelineByDate(date: LocalDate): Flow<List<TimelineEntry>>
    suspend fun saveTimeline(entry: TimelineEntry): Long
    suspend fun toggleTimelineDone(id: Long, isDone: Boolean)
    suspend fun deleteTimeline(id: Long)

    fun observeCategories(): Flow<List<ExpenseCategory>>
    fun observeTransactionsByMonth(month: YearMonth): Flow<List<ExpenseTransaction>>
    fun observeTransactionsByDate(date: LocalDate): Flow<List<ExpenseTransaction>>
    suspend fun saveTransaction(tx: ExpenseTransaction): Long
    suspend fun deleteTransaction(id: Long)

    fun observeMonthlyBudget(month: YearMonth): Flow<Long?>
    suspend fun saveMonthlyBudget(month: YearMonth, limitAmount: Long)
}
