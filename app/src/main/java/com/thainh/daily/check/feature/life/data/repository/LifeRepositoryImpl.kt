package com.thainh.daily.check.feature.life.data.repository

import android.content.Context
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.database.dao.LifeDao
import com.thainh.daily.check.core.database.entity.BudgetEntity
import com.thainh.daily.check.core.database.entity.CategoryEntity
import com.thainh.daily.check.core.database.entity.ScheduleEntity
import com.thainh.daily.check.core.database.entity.TimelineEntryEntity
import com.thainh.daily.check.core.database.entity.TransactionEntity
import com.thainh.daily.check.core.notification.NotificationHelper
import com.thainh.daily.check.feature.life.domain.model.ExpenseCategory
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.ScheduleKind
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import com.thainh.daily.check.feature.life.domain.model.TransactionType
import com.thainh.daily.check.feature.life.domain.repository.LifeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LifeRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: LifeDao
) : LifeRepository {

    override fun observeSchedules(): Flow<List<ScheduleItem>> =
        dao.observeSchedules().map { list -> list.map { it.toDomain() } }

    override fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ScheduleItem>> =
        dao.observeSchedulesByDay(dayOfWeek).map { list -> list.map { it.toDomain() } }

    override suspend fun saveSchedule(item: ScheduleItem): Long = dao.upsertSchedule(item.toEntity())

    override suspend fun deleteSchedule(id: Long) = dao.deleteScheduleById(id)

    override fun observeTimelineByDate(date: LocalDate): Flow<List<TimelineEntry>> =
        dao.observeTimelineByDate(date.toString()).map { list -> list.map { it.toDomain() } }

    override suspend fun saveTimeline(entry: TimelineEntry): Long = dao.upsertTimeline(entry.toEntity())

    override suspend fun toggleTimelineDone(id: Long, isDone: Boolean) = dao.toggleTimelineDone(id, isDone)

    override suspend fun deleteTimeline(id: Long) = dao.deleteTimelineById(id)

    override fun observeCategories(): Flow<List<ExpenseCategory>> =
        dao.observeCategories().map { list -> list.map { it.toDomain() } }

    override fun observeTransactionsByMonth(month: YearMonth): Flow<List<ExpenseTransaction>> =
        combine(
            dao.observeTransactionsByMonth(month.toString()),
            dao.observeCategories()
        ) { txs, cats ->
            val catMap = cats.associateBy { it.id }
            txs.map { tx ->
                val c = catMap[tx.categoryId]
                tx.toDomain(c?.name.orEmpty(), c?.colorHex ?: "#64748B")
            }
        }

    override fun observeTransactionsByDate(date: LocalDate): Flow<List<ExpenseTransaction>> =
        combine(
            dao.observeTransactionsByDate(date.toString()),
            dao.observeCategories()
        ) { txs, cats ->
            val catMap = cats.associateBy { it.id }
            txs.map { tx ->
                val c = catMap[tx.categoryId]
                tx.toDomain(c?.name.orEmpty(), c?.colorHex ?: "#64748B")
            }
        }

    override suspend fun saveTransaction(tx: ExpenseTransaction): Long {
        val id = dao.upsertTransaction(tx.toEntity())
        if (tx.type == TransactionType.EXPENSE) {
            checkAndNotifyBudget(YearMonth.from(tx.date))
        }
        return id
    }

    private suspend fun checkAndNotifyBudget(ym: YearMonth) {
        val budget = dao.observeMonthlyBudget(ym.toString()).first()?.limitAmount ?: return
        if (budget <= 0L) return
        val spent = dao.observeTransactionsByMonth(ym.toString()).first()
            .filter { it.type == TransactionType.EXPENSE.key }
            .sumOf { it.amount }
        val pct = ((spent * 100L) / budget).toInt()
        if (pct >= 100) {
            NotificationHelper.showNotification(
                context,
                NotificationHelper.CHANNEL_BUDGET,
                80_001,
                "Vượt ngân sách tháng ${Formatters.formatYearMonth(ym)}!",
                "Đã chi ${Formatters.formatVnd(spent)} / ${Formatters.formatVnd(budget)} ($pct%)"
            )
        } else if (pct >= 80) {
            NotificationHelper.showNotification(
                context,
                NotificationHelper.CHANNEL_BUDGET,
                80_001,
                "Cảnh báo ngân sách ($pct%)",
                "Đã chi ${Formatters.formatVnd(spent)} / ${Formatters.formatVnd(budget)}"
            )
        }
    }

    override suspend fun deleteTransaction(id: Long) = dao.deleteTransactionById(id)

    override fun observeMonthlyBudget(month: YearMonth): Flow<Long?> =
        dao.observeMonthlyBudget(month.toString()).map { it?.limitAmount }

    override suspend fun saveMonthlyBudget(month: YearMonth, limitAmount: Long) {
        dao.replaceMonthlyBudget(
            yearMonth = month.toString(),
            entity = BudgetEntity(
                yearMonth = month.toString(),
                categoryId = null,
                limitAmount = limitAmount
            )
        )
    }

    private fun ScheduleEntity.toDomain() = ScheduleItem(
        id = id,
        kind = ScheduleKind.fromKey(kind),
        title = title,
        place = place,
        person = person,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        colorHex = colorHex,
        remindMinutesBefore = remindMinutesBefore,
        hourlyRate = hourlyRate
    )

    private fun ScheduleItem.toEntity() = ScheduleEntity(
        id = id,
        kind = kind.key,
        title = title,
        place = place,
        person = person,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        colorHex = colorHex,
        remindMinutesBefore = remindMinutesBefore,
        hourlyRate = hourlyRate
    )

    private fun TimelineEntryEntity.toDomain() = TimelineEntry(
        id = id,
        date = Formatters.parseDateOrNull(date) ?: LocalDate.now(),
        startTime = startTime,
        endTime = endTime,
        title = title,
        category = category,
        isDone = isDone,
        note = note
    )

    private fun TimelineEntry.toEntity() = TimelineEntryEntity(
        id = id,
        date = date.toString(),
        startTime = startTime,
        endTime = endTime,
        title = title,
        category = category,
        isDone = isDone,
        note = note
    )

    private fun CategoryEntity.toDomain() = ExpenseCategory(
        id = id,
        name = name,
        iconKey = iconKey,
        colorHex = colorHex,
        type = TransactionType.fromKey(type),
        isDefault = isDefault
    )

    private fun TransactionEntity.toDomain(catName: String, catColor: String) = ExpenseTransaction(
        id = id,
        type = TransactionType.fromKey(type),
        amount = amount,
        categoryId = categoryId,
        categoryName = catName,
        categoryColorHex = catColor,
        date = Formatters.parseDateOrNull(date) ?: LocalDate.now(),
        time = time,
        note = note
    )

    private fun ExpenseTransaction.toEntity() = TransactionEntity(
        id = id,
        type = type.key,
        amount = amount,
        categoryId = categoryId,
        date = date.toString(),
        time = time,
        note = note
    )
}
