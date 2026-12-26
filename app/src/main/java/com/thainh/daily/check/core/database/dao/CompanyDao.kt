package com.thainh.daily.check.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.database.entity.CompanyEventEntity
import com.thainh.daily.check.core.database.entity.SalaryAdjustmentEntity
import com.thainh.daily.check.core.database.entity.TaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanyDao {
    // Attendance
    @Query("SELECT * FROM attendances WHERE date LIKE :yearMonthPrefix || '%' ORDER BY date DESC")
    fun observeAttendanceByMonth(yearMonthPrefix: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendances WHERE date = :date LIMIT 1")
    fun observeAttendanceByDate(date: String): Flow<AttendanceEntity?>

    @Query("SELECT * FROM attendances WHERE date = :date LIMIT 1")
    suspend fun getAttendanceByDate(date: String): AttendanceEntity?

    @Query("SELECT * FROM attendances WHERE date LIKE :yearMonthPrefix || '%' ORDER BY date ASC")
    suspend fun getAttendanceByMonthOnce(yearMonthPrefix: String): List<AttendanceEntity>

    @Query("SELECT * FROM attendances")
    suspend fun getAllAttendancesOnce(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entity: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAttendances(entities: List<AttendanceEntity>)

    @Query("DELETE FROM attendances WHERE id = :id")
    suspend fun deleteAttendanceById(id: Long)

    @Query("DELETE FROM attendances")
    suspend fun clearAttendances()

    // Salary Adjustments
    @Query("SELECT * FROM salary_adjustments WHERE yearMonth = :yearMonth ORDER BY id DESC")
    fun observeAdjustmentsByMonth(yearMonth: String): Flow<List<SalaryAdjustmentEntity>>

    @Query("SELECT * FROM salary_adjustments WHERE yearMonth = :yearMonth")
    suspend fun getAdjustmentsByMonthOnce(yearMonth: String): List<SalaryAdjustmentEntity>

    @Query("SELECT * FROM salary_adjustments")
    suspend fun getAllAdjustmentsOnce(): List<SalaryAdjustmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdjustment(entity: SalaryAdjustmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAdjustments(entities: List<SalaryAdjustmentEntity>)

    @Query("DELETE FROM salary_adjustments WHERE id = :id")
    suspend fun deleteAdjustmentById(id: Long)

    @Query("DELETE FROM salary_adjustments")
    suspend fun clearAdjustments()

    // Company Events
    @Query("SELECT * FROM company_events ORDER BY date ASC, startTime ASC")
    fun observeCompanyEvents(): Flow<List<CompanyEventEntity>>

    @Query("SELECT * FROM company_events WHERE date = :date ORDER BY startTime ASC")
    fun observeCompanyEventsByDate(date: String): Flow<List<CompanyEventEntity>>

    @Query("SELECT * FROM company_events")
    suspend fun getAllCompanyEventsOnce(): List<CompanyEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompanyEvent(entity: CompanyEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCompanyEvents(entities: List<CompanyEventEntity>)

    @Query("DELETE FROM company_events WHERE id = :id")
    suspend fun deleteCompanyEventById(id: Long)

    @Query("DELETE FROM company_events")
    suspend fun clearCompanyEvents()

    // Tasks
    @Query("SELECT * FROM tasks ORDER BY CASE status WHEN 'TODO' THEN 0 WHEN 'DOING' THEN 1 ELSE 2 END, CASE priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, dueDate ASC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueDate = :date ORDER BY dueTime ASC")
    fun observeTasksByDate(date: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(entity: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTasks(entities: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()
}
