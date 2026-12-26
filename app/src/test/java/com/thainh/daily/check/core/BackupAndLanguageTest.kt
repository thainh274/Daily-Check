package com.thainh.daily.check.core

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.thainh.daily.check.core.backup.BackupManager
import com.thainh.daily.check.core.backup.BackupPayload
import com.thainh.daily.check.core.common.AppThemeBackground
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.database.entity.CalendarEventEntity
import com.thainh.daily.check.core.database.entity.JobApplicationEntity
import com.thainh.daily.check.core.database.entity.OfferEntity
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.core.locale.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndLanguageTest {

    @Test
    fun defaultLanguageIsVietnamese_andHandlesAll13LanguagesAndRegionTags() {
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.DEFAULT)
        assertEquals("vi", AppLanguage.DEFAULT.code)
        assertEquals(13, AppLanguage.entries.size)

        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode(""))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("unknown"))
        assertEquals(AppLanguage.VIETNAMESE, AppLanguage.fromCode("vi-VN"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en-US"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromCode("id"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromCode("id-ID"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromCode("in"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar_SA"))
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromCode("ko-KR"))
    }

    @Test
    fun appThemeBackground_resolvesAll5ThemesAndFallback() {
        assertEquals(5, AppThemeBackground.entries.size)
        assertEquals(AppThemeBackground.AURORA, AppThemeBackground.fromKey(null))
        assertEquals(AppThemeBackground.AURORA, AppThemeBackground.fromKey("INVALID"))
        assertEquals(AppThemeBackground.TET_BLOSSOM, AppThemeBackground.fromKey("TET_BLOSSOM"))
        assertEquals(AppThemeBackground.OCEAN, AppThemeBackground.fromKey("OCEAN"))
        assertEquals(AppThemeBackground.FOREST, AppThemeBackground.fromKey("FOREST"))
        assertEquals(AppThemeBackground.MINIMAL, AppThemeBackground.fromKey("MINIMAL"))
    }

    @Test
    fun formatters_handleCurrencyCompactTimeAndInvalidParsingSafely() {
        assertEquals("0 ₫", Formatters.formatVnd(0L))
        assertEquals("18.000.000 ₫", Formatters.formatVnd(18_000_000L))
        assertEquals("+500.000 ₫", Formatters.formatVnd(500_000L, showSign = true))
        assertEquals("-250.000 ₫", Formatters.formatVnd(-250_000L))

        assertEquals("500", Formatters.formatCompactVnd(500L))
        assertEquals("15K", Formatters.formatCompactVnd(15_000L))
        assertEquals("12.5M", Formatters.formatCompactVnd(12_500_000L))
        assertEquals("1.5B", Formatters.formatCompactVnd(1_500_000_000L))
        assertEquals("-2.0M", Formatters.formatCompactVnd(-2_000_000L))

        assertEquals("0h", Formatters.formatMinutesAsHours(-30))
        assertEquals("0h 45m", Formatters.formatMinutesAsHours(45))
        assertEquals("2h", Formatters.formatMinutesAsHours(120))
        assertEquals("2h 15m", Formatters.formatMinutesAsHours(135))

        assertNull(Formatters.parseDateOrNull("not-a-date"))
        assertNull(Formatters.parseTimeOrNull("99:99"))
        assertNull(Formatters.parseDateOrNull(null))
    }

    @Test
    fun backupPayload_roundTripPartialJsonAndInvalidRejection() {
        val original = BackupPayload(
            calendarEvents = listOf(
                CalendarEventEntity(id = 1, title = "Giỗ ông nội", type = "DEATH_ANNIVERSARY", dateType = "LUNAR", day = 17, month = 11)
            ),
            attendances = listOf(
                AttendanceEntity(id = 1, date = "2026-12-26", checkIn = "08:20", checkOut = "17:40", otMinutes = 30)
            ),
            jobApplications = listOf(
                JobApplicationEntity(id = 1, company = "TechCorp", position = "Android Engineer", appliedDate = "2026-12-20", status = "OFFERED")
            ),
            jobOffers = listOf(
                OfferEntity(jobId = 1, salary = "45M Gross", benefits = "13th month", decision = "PENDING")
            ),
            workShift = WorkShiftConfig(startTime = "09:00", endTime = "18:00"),
            salaryConfig = SalaryConfig(baseSalary = 35_000_000L, dependentsCount = 2)
        )

        val json = Gson().toJson(original)
        val restored = BackupManager.parseAndValidate(json)
        assertEquals(original.calendarEvents, restored.calendarEvents)
        assertEquals(original.attendances, restored.attendances)
        assertEquals(original.jobApplications, restored.jobApplications)
        assertEquals(original.jobOffers, restored.jobOffers)
        assertEquals(original.workShift, restored.workShift)
        assertEquals(original.salaryConfig, restored.salaryConfig)

        // Partial JSON with missing lists should safely parse without NPE
        val partial = BackupManager.parseAndValidate("""{"version":1}""")
        assertTrue(partial.calendarEvents.orEmpty().isEmpty())
        assertTrue(partial.transactions.orEmpty().isEmpty())

        // Unsupported version throws IllegalArgumentException
        var badVersionThrew = false
        try {
            BackupManager.parseAndValidate("""{"version":0}""")
        } catch (_: IllegalArgumentException) {
            badVersionThrew = true
        }
        assertTrue(badVersionThrew)

        // Malformed JSON throws JsonSyntaxException
        var malformedThrew = false
        try {
            BackupManager.parseAndValidate("{broken json")
        } catch (_: JsonSyntaxException) {
            malformedThrew = true
        }
        assertTrue(malformedThrew)
    }
}
