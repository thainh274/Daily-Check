package com.thainh.daily.check.core

import com.thainh.daily.check.core.database.DatabaseSeeder
import com.thainh.daily.check.core.database.dao.CompanyDao
import com.thainh.daily.check.core.database.dao.LifeDao
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.company.data.repository.CompanyRepositoryImpl
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class ConcurrencySafetyTest {

    @Test
    fun databaseSeeder_20ConcurrentCallsSeedExactlyOnce() = runBlocking {
        val count = AtomicInteger(0)
        val insertCalls = AtomicInteger(0)
        val dao = mockk<LifeDao>(relaxed = true)
        coEvery { dao.countCategories() } coAnswers {
            delay(5) // simulate disk latency that would trigger a race without Mutex
            count.get()
        }
        coEvery { dao.insertAllCategories(any()) } coAnswers {
            insertCalls.incrementAndGet()
            count.addAndGet(firstArg<List<*>>().size)
        }

        val seeder = DatabaseSeeder(dao)
        (1..20).map {
            async(Dispatchers.Default) { seeder.seedDefaultsIfNeeded() }
        }.awaitAll()

        assertEquals(1, insertCalls.get())
        assertEquals(12, count.get())
    }

    @Test
    fun attendanceQuickCheckInAndOut_concurrentCallsDoNotOverwriteEachOther() = runBlocking {
        val stored = AtomicReference<AttendanceEntity?>(null)
        val dao = mockk<CompanyDao>(relaxed = true)
        val scheduler = mockk<ReminderScheduler>(relaxed = true)
        coEvery { dao.getAttendanceByDate(any()) } coAnswers {
            delay(10)
            stored.get()
        }
        coEvery { dao.upsertAttendance(any()) } coAnswers {
            stored.set(firstArg())
            1L
        }

        val repo = CompanyRepositoryImpl(dao, scheduler)
        val date = LocalDate.of(2026, 12, 26)

        val j1 = async(Dispatchers.Default) { repo.quickCheckIn(date, "08:30") }
        val j2 = async(Dispatchers.Default) { repo.quickCheckOut(date, "18:00", 480, 60, false) }
        awaitAll(j1, j2)

        val finalRecord = stored.get()
        assertNotNull(finalRecord)
        assertEquals("08:30", finalRecord?.checkIn)
        assertEquals("18:00", finalRecord?.checkOut)
    }

    @Test
    fun lunarCache_parallelThreadsConvertWithoutCorruption() = runBlocking {
        val target = LocalDate.of(2026, 2, 17)
        val results = (1..16).map { idx ->
            async(Dispatchers.Default) {
                (0..100).map { offset ->
                    LunarCalendarEngine.solarToLunar(target.plusDays(offset.toLong()))
                }
            }
        }.awaitAll()

        val baseline = results.first()
        results.forEach { assertEquals(baseline, it) }
        assertEquals(1, baseline.first().day)
        assertEquals(1, baseline.first().month)
        assertEquals(2026, baseline.first().year)
    }
}
