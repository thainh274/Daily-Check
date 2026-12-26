package com.thainh.daily.check.core.lunar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarCalendarEngineTest {

    @Test
    fun knownTetNguyenDanDates_convertAccuratelyAcrossDecades() {
        val tetCases = listOf(
            Triple(LocalDate.of(2000, 2, 5), 2000, "Canh Thìn"),
            Triple(LocalDate.of(2010, 2, 14), 2010, "Canh Dần"),
            Triple(LocalDate.of(2020, 1, 25), 2020, "Canh Tý"),
            Triple(LocalDate.of(2023, 1, 22), 2023, "Quý Mão"),
            Triple(LocalDate.of(2024, 2, 10), 2024, "Giáp Thìn"),
            Triple(LocalDate.of(2025, 1, 29), 2025, "Ất Tỵ"),
            Triple(LocalDate.of(2026, 2, 17), 2026, "Bính Ngọ"),
            Triple(LocalDate.of(2027, 2, 6), 2027, "Đinh Mùi"),
            Triple(LocalDate.of(2028, 1, 26), 2028, "Mậu Thân")
        )
        for ((solar, expectedLunarYear, expectedCanChi) in tetCases) {
            val lunar = LunarCalendarEngine.solarToLunar(solar)
            assertEquals("Tet day for $solar", 1, lunar.day)
            assertEquals("Tet month for $solar", 1, lunar.month)
            assertEquals("Tet year for $solar", expectedLunarYear, lunar.year)
            assertFalse(lunar.isLeapMonth)
            assertEquals(expectedCanChi, LunarCalendarEngine.canChiYear(lunar.year))

            val roundTrip = LunarCalendarEngine.lunarToSolar(1, 1, expectedLunarYear, false)
            assertEquals(solar, roundTrip)
        }
    }

    @Test
    fun fullTwoYearsRoundTrip_everySingleDayOf2025And2026MatchesExactly() {
        var cursor = LocalDate.of(2025, 1, 1)
        val end = LocalDate.of(2026, 12, 31)
        var count = 0
        while (!cursor.isAfter(end)) {
            val lunar = LunarCalendarEngine.solarToLunar(cursor)
            val back = LunarCalendarEngine.lunarToSolar(lunar.day, lunar.month, lunar.year, lunar.isLeapMonth)
            assertEquals("Round trip failed on $cursor -> $lunar", cursor, back)
            assertTrue(lunar.day in 1..30)
            assertTrue(lunar.month in 1..12)
            cursor = cursor.plusDays(1)
            count++
        }
        assertEquals(730, count)
    }

    @Test
    fun leapMonths_2023And2025_andNonLeapFallback() {
        // 2023 leap month 2: 22/03/2023 is 1/2 leap
        val leap2023 = LunarCalendarEngine.solarToLunar(LocalDate.of(2023, 3, 22))
        assertEquals(LunarDate(1, 2, 2023, true), leap2023)
        assertEquals("1/2N", leap2023.shortLabel())
        assertEquals(LocalDate.of(2023, 3, 22), LunarCalendarEngine.lunarToSolar(1, 2, 2023, true))

        // 2025 leap month 6: 25/07/2025 is 1/6 leap
        val leap2025 = LunarCalendarEngine.solarToLunar(LocalDate.of(2025, 7, 25))
        assertEquals(LunarDate(1, 6, 2025, true), leap2025)
        assertEquals(LocalDate.of(2025, 7, 25), LunarCalendarEngine.lunarToSolar(1, 6, 2025, true))

        // Requesting leap month 6 in non-leap year 2026 falls back cleanly to regular month 6
        val fallback2026 = LunarCalendarEngine.lunarToSolar(15, 6, 2026, lunarLeap = true)
        val regular2026 = LunarCalendarEngine.lunarToSolar(15, 6, 2026, lunarLeap = false)
        assertEquals(regular2026, fallback2026)

        // Day 30 in a 29-day lunar month (Chạp 2025 -> 16/02/2026 is 29/12) clamps to day 29
        val clamped = LunarCalendarEngine.lunarToSolar(30, 12, 2025, false)
        assertEquals(LocalDate.of(2026, 2, 16), clamped)
    }

    @Test
    fun giaoThua_worksForBoth29DayAnd30DayChap_andHolidayFiltersWork() {
        // 2024 had 30 Chạp (09/02/2024)
        assertTrue(LunarCalendarEngine.isLastDayOfLunarYear(LocalDate.of(2024, 2, 9)))
        // 2025 had 29 Chạp (28/01/2025)
        assertTrue(LunarCalendarEngine.isLastDayOfLunarYear(LocalDate.of(2025, 1, 28)))
        // 2026 has 29 Chạp (16/02/2026)
        val eve2026 = LocalDate.of(2026, 2, 16)
        assertTrue(LunarCalendarEngine.isLastDayOfLunarYear(eve2026))
        assertFalse(LunarCalendarEngine.isLastDayOfLunarYear(LocalDate.of(2026, 2, 15)))

        assertTrue(VietnameseHolidays.getHolidaysOn(eve2026, showSolar = false, showLunar = true).any { it.name.contains("Giao thừa") })
        assertTrue(VietnameseHolidays.getHolidaysOn(eve2026, showSolar = true, showLunar = false).isEmpty())

        // Exact holiday day returns daysUntil = 0
        val onNationalDay = VietnameseHolidays.getNextHoliday(LocalDate.of(2026, 9, 2))
        assertNotNull(onNationalDay)
        assertEquals("Quốc khánh Việt Nam", onNationalDay!!.first.name)
        assertEquals(0L, onNationalDay.second)

        // Both disabled returns null
        assertNull(VietnameseHolidays.getNextHoliday(LocalDate.of(2026, 12, 26), showSolar = false, showLunar = false))
    }

    @Test
    fun auspiciousHoursCanChiAndSolarTerms_validAcrossSeasons() {
        val sampleDates = listOf(
            LocalDate.of(2026, 2, 4),
            LocalDate.of(2026, 6, 21),
            LocalDate.of(2026, 9, 23),
            LocalDate.of(2026, 12, 26)
        )
        for (date in sampleDates) {
            assertEquals(6, LunarCalendarEngine.auspiciousHours(date).size)
            assertTrue(LunarCalendarEngine.solarTerm(date).isNotBlank())
            assertTrue(LunarCalendarEngine.canChiDay(date).contains(" "))
            val lunar = LunarCalendarEngine.solarToLunar(date)
            assertTrue(LunarCalendarEngine.canChiMonth(lunar.month, lunar.year).contains(" "))
        }
    }
}
