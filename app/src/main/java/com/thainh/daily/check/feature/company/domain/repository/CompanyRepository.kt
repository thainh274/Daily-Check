package com.thainh.daily.check.feature.company.domain.repository

import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

interface CompanyRepository {
    fun observeAttendance(month: YearMonth): Flow<List<AttendanceRecord>>
    fun observeAttendanceForDate(date: LocalDate): Flow<AttendanceRecord?>
    suspend fun getAttendanceOnce(month: YearMonth): List<AttendanceRecord>
    suspend fun saveAttendance(record: AttendanceRecord): Long
    suspend fun deleteAttendance(id: Long)
    suspend fun quickCheckIn(date: LocalDate, time: String)
    suspend fun quickCheckOut(
        date: LocalDate,
        time: String,
        standardWorkMinutes: Int,
        lunchBreakMinutes: Int = 60,
        isNightShift: Boolean = false
    )

    fun observeAdjustments(month: YearMonth): Flow<List<SalaryAdjustment>>
    suspend fun getAdjustmentsOnce(month: YearMonth): List<SalaryAdjustment>
    suspend fun addAdjustment(adjustment: SalaryAdjustment): Long
    suspend fun deleteAdjustment(id: Long)

    fun observeCompanyEvents(): Flow<List<CompanyEvent>>
    fun observeCompanyEventsByDate(date: LocalDate): Flow<List<CompanyEvent>>
    suspend fun saveCompanyEvent(event: CompanyEvent): Long
    suspend fun deleteCompanyEvent(id: Long)

    fun observeTasks(): Flow<List<CompanyTask>>
    fun observeTasksByDate(date: LocalDate): Flow<List<CompanyTask>>
    suspend fun saveTask(task: CompanyTask): Long
    suspend fun deleteTask(id: Long)
}
