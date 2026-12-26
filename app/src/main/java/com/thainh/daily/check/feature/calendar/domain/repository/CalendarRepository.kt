package com.thainh.daily.check.feature.calendar.domain.repository

import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import kotlinx.coroutines.flow.Flow

interface CalendarRepository {
    fun observeEvents(): Flow<List<CalendarEvent>>
    suspend fun saveEvent(event: CalendarEvent): Long
    suspend fun deleteEvent(id: Long)
}
