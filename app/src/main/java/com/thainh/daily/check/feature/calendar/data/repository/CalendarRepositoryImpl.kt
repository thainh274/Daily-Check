package com.thainh.daily.check.feature.calendar.data.repository

import com.thainh.daily.check.core.database.dao.CalendarEventDao
import com.thainh.daily.check.core.database.entity.CalendarEventEntity
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.calendar.domain.model.CalendarDateType
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.model.CalendarEventType
import com.thainh.daily.check.feature.calendar.domain.model.RepeatMode
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepositoryImpl @Inject constructor(
    private val dao: CalendarEventDao,
    private val reminderScheduler: ReminderScheduler
) : CalendarRepository {

    override fun observeEvents(): Flow<List<CalendarEvent>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveEvent(event: CalendarEvent): Long {
        val id = dao.insert(event.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
        return id
    }

    override suspend fun deleteEvent(id: Long) {
        dao.deleteById(id)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    private fun CalendarEventEntity.toDomain() = CalendarEvent(
        id = id,
        title = title,
        type = CalendarEventType.fromKey(type),
        dateType = CalendarDateType.fromKey(dateType),
        day = day,
        month = month,
        year = year,
        isLeapMonth = isLeapMonth,
        repeatMode = RepeatMode.fromKey(repeatMode),
        remindDaysBefore = remindDaysBefore,
        remindTime = remindTime,
        colorHex = colorHex,
        note = note,
        enabled = enabled
    )

    private fun CalendarEvent.toEntity() = CalendarEventEntity(
        id = id,
        title = title,
        type = type.key,
        dateType = dateType.key,
        day = day,
        month = month,
        year = year,
        isLeapMonth = isLeapMonth,
        repeatMode = repeatMode.key,
        remindDaysBefore = remindDaysBefore,
        remindTime = remindTime,
        colorHex = colorHex,
        note = note,
        enabled = enabled
    )
}
