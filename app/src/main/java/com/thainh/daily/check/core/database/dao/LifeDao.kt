package com.thainh.daily.check.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.thainh.daily.check.core.database.entity.BudgetEntity
import com.thainh.daily.check.core.database.entity.CategoryEntity
import com.thainh.daily.check.core.database.entity.ScheduleEntity
import com.thainh.daily.check.core.database.entity.TimelineEntryEntity
import com.thainh.daily.check.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeDao {
    // Schedules (Class / Work)
    @Query("SELECT * FROM schedules ORDER BY dayOfWeek ASC, startTime ASC")
    fun observeSchedules(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE dayOfWeek = :dayOfWeek ORDER BY startTime ASC")
    fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun getAllSchedulesOnce(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(entity: ScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSchedules(entities: List<ScheduleEntity>)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteScheduleById(id: Long)

    @Query("DELETE FROM schedules")
    suspend fun clearSchedules()

    // Timeline Entries
    @Query("SELECT * FROM timeline_entries WHERE date = :date ORDER BY startTime ASC")
    fun observeTimelineByDate(date: String): Flow<List<TimelineEntryEntity>>

    @Query("SELECT * FROM timeline_entries")
    suspend fun getAllTimelineOnce(): List<TimelineEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTimeline(entity: TimelineEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTimeline(entities: List<TimelineEntryEntity>)

    @Query("UPDATE timeline_entries SET isDone = :isDone WHERE id = :id")
    suspend fun toggleTimelineDone(id: Long, isDone: Boolean)

    @Query("DELETE FROM timeline_entries WHERE id = :id")
    suspend fun deleteTimelineById(id: Long)

    @Query("DELETE FROM timeline_entries")
    suspend fun clearTimeline()

    // Categories
    @Query("SELECT * FROM categories ORDER BY type ASC, id ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(entity: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCategories(entities: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    // Transactions
    @Query("SELECT * FROM transactions WHERE date LIKE :yearMonthPrefix || '%' ORDER BY date DESC, time DESC, id DESC")
    fun observeTransactionsByMonth(yearMonthPrefix: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE date = :date ORDER BY time DESC")
    fun observeTransactionsByDate(date: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(entity: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTransactions(entities: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    // Budgets
    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth AND categoryId IS NULL LIMIT 1")
    fun observeMonthlyBudget(yearMonth: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(entity: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE yearMonth = :yearMonth AND categoryId IS NULL")
    suspend fun deleteMonthlyBudget(yearMonth: String)

    @Transaction
    suspend fun replaceMonthlyBudget(yearMonth: String, entity: BudgetEntity) {
        deleteMonthlyBudget(yearMonth)
        upsertBudget(entity)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBudgets(entities: List<BudgetEntity>)

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()
}
