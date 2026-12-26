package com.thainh.daily.check.feature.company.data.repository

import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.database.dao.CompanyDao
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.database.entity.CompanyEventEntity
import com.thainh.daily.check.core.database.entity.SalaryAdjustmentEntity
import com.thainh.daily.check.core.database.entity.TaskEntity
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.company.domain.model.AdjustmentType
import com.thainh.daily.check.feature.company.domain.model.AttendanceDayType
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.OtType
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import com.thainh.daily.check.feature.company.domain.model.TaskPriority
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CompanyRepositoryImpl @Inject constructor(
    private val dao: CompanyDao,
    private val reminderScheduler: ReminderScheduler
) : CompanyRepository {

    private val attendanceMutex = Mutex()

    override fun observeAttendance(month: YearMonth): Flow<List<AttendanceRecord>> =
        dao.observeAttendanceByMonth(month.toString()).map { list -> list.map { it.toDomain() } }

    override fun observeAttendanceForDate(date: LocalDate): Flow<AttendanceRecord?> =
        dao.observeAttendanceByDate(date.toString()).map { it?.toDomain() }

    override suspend fun getAttendanceOnce(month: YearMonth): List<AttendanceRecord> =
        dao.getAttendanceByMonthOnce(month.toString()).map { it.toDomain() }

    override suspend fun saveAttendance(record: AttendanceRecord): Long =
        dao.upsertAttendance(record.toEntity())

    override suspend fun deleteAttendance(id: Long) = dao.deleteAttendanceById(id)

    override suspend fun quickCheckIn(date: LocalDate, time: String) = attendanceMutex.withLock {
        val existing = dao.getAttendanceByDate(date.toString())
        val updated = existing?.copy(
            checkIn = time,
            dayType = AttendanceDayType.WORK.key
        ) ?: AttendanceEntity(
            date = date.toString(),
            checkIn = time,
            dayType = AttendanceDayType.WORK.key
        )
        dao.upsertAttendance(updated)
        Unit
    }

    override suspend fun quickCheckOut(
        date: LocalDate,
        time: String,
        standardWorkMinutes: Int,
        lunchBreakMinutes: Int,
        isNightShift: Boolean
    ) = attendanceMutex.withLock {
        val existing = dao.getAttendanceByDate(date.toString())
        val checkInTime = Formatters.parseTimeOrNull(existing?.checkIn)
        val checkOutTime = Formatters.parseTimeOrNull(time)
        var computedOt = existing?.otMinutes ?: 0
        if (checkInTime != null && checkOutTime != null) {
            var raw = ChronoUnit.MINUTES.between(checkInTime, checkOutTime).toInt()
            if (raw <= 0 && isNightShift) raw += 24 * 60
            val net = if (raw > 0) {
                (raw - if (raw > 300) lunchBreakMinutes.coerceAtLeast(0) else 0).coerceAtLeast(0)
            } else 0
            if (net > standardWorkMinutes + 15) {
                computedOt = net - standardWorkMinutes
            }
        }
        val otType = if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) {
            OtType.WEEKEND.key
        } else OtType.WEEKDAY.key

        val updated = existing?.copy(
            checkOut = time,
            dayType = AttendanceDayType.WORK.key,
            otMinutes = computedOt,
            otType = otType
        ) ?: AttendanceEntity(
            date = date.toString(),
            checkOut = time,
            dayType = AttendanceDayType.WORK.key,
            otMinutes = computedOt,
            otType = otType
        )
        dao.upsertAttendance(updated)
        Unit
    }

    override fun observeAdjustments(month: YearMonth): Flow<List<SalaryAdjustment>> =
        dao.observeAdjustmentsByMonth(month.toString()).map { list -> list.map { it.toDomain() } }

    override suspend fun getAdjustmentsOnce(month: YearMonth): List<SalaryAdjustment> =
        dao.getAdjustmentsByMonthOnce(month.toString()).map { it.toDomain() }

    override suspend fun addAdjustment(adjustment: SalaryAdjustment): Long =
        dao.insertAdjustment(adjustment.toEntity())

    override suspend fun deleteAdjustment(id: Long) = dao.deleteAdjustmentById(id)

    override fun observeCompanyEvents(): Flow<List<CompanyEvent>> =
        dao.observeCompanyEvents().map { list -> list.map { it.toDomain() } }

    override fun observeCompanyEventsByDate(date: LocalDate): Flow<List<CompanyEvent>> =
        dao.observeCompanyEventsByDate(date.toString()).map { list -> list.map { it.toDomain() } }

    override suspend fun saveCompanyEvent(event: CompanyEvent): Long {
        val id = dao.upsertCompanyEvent(event.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
        return id
    }

    override suspend fun deleteCompanyEvent(id: Long) {
        dao.deleteCompanyEventById(id)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    override fun observeTasks(): Flow<List<CompanyTask>> =
        dao.observeTasks().map { list -> list.map { it.toDomain() } }

    override fun observeTasksByDate(date: LocalDate): Flow<List<CompanyTask>> =
        dao.observeTasksByDate(date.toString()).map { list -> list.map { it.toDomain() } }

    override suspend fun saveTask(task: CompanyTask): Long {
        val id = dao.upsertTask(task.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
        return id
    }

    override suspend fun deleteTask(id: Long) {
        dao.deleteTaskById(id)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    private fun AttendanceEntity.toDomain() = AttendanceRecord(
        id = id,
        date = Formatters.parseDateOrNull(date) ?: LocalDate.now(),
        checkIn = checkIn,
        checkOut = checkOut,
        dayType = AttendanceDayType.fromKey(dayType),
        otMinutes = otMinutes,
        otType = OtType.fromKey(otType),
        note = note
    )

    private fun AttendanceRecord.toEntity() = AttendanceEntity(
        id = id,
        date = date.toString(),
        checkIn = checkIn,
        checkOut = checkOut,
        dayType = dayType.key,
        otMinutes = otMinutes,
        otType = otType.key,
        note = note
    )

    private fun SalaryAdjustmentEntity.toDomain() = SalaryAdjustment(
        id = id,
        yearMonth = yearMonth,
        type = AdjustmentType.fromKey(type),
        title = title,
        amount = amount,
        note = note
    )

    private fun SalaryAdjustment.toEntity() = SalaryAdjustmentEntity(
        id = id,
        yearMonth = yearMonth,
        type = type.key,
        title = title,
        amount = amount,
        note = note
    )

    private fun CompanyEventEntity.toDomain() = CompanyEvent(
        id = id,
        title = title,
        date = Formatters.parseDateOrNull(date) ?: LocalDate.now(),
        startTime = startTime,
        endTime = endTime,
        location = location,
        description = description,
        remindMinutesBefore = remindMinutesBefore
    )

    private fun CompanyEvent.toEntity() = CompanyEventEntity(
        id = id,
        title = title,
        date = date.toString(),
        startTime = startTime,
        endTime = endTime,
        location = location,
        description = description,
        remindMinutesBefore = remindMinutesBefore
    )

    private fun TaskEntity.toDomain() = CompanyTask(
        id = id,
        title = title,
        description = description,
        priority = TaskPriority.fromKey(priority),
        dueDate = Formatters.parseDateOrNull(dueDate),
        dueTime = dueTime,
        status = TaskStatus.fromKey(status),
        createdAt = createdAt,
        completedAt = completedAt
    )

    private fun CompanyTask.toEntity() = TaskEntity(
        id = id,
        title = title,
        description = description,
        priority = priority.key,
        dueDate = dueDate?.toString(),
        dueTime = dueTime,
        status = status.key,
        createdAt = createdAt,
        completedAt = completedAt
    )
}
