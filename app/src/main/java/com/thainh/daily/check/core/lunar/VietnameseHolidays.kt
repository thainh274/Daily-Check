package com.thainh.daily.check.core.lunar

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class VietnameseHoliday(
    val name: String,
    val isLunar: Boolean,
    val isPublicHoliday: Boolean = false
)

object VietnameseHolidays {

    private data class FixedHoliday(val day: Int, val month: Int, val name: String, val isPublic: Boolean)

    private val solarHolidays = listOf(
        FixedHoliday(1, 1, "Tết Dương lịch", true),
        FixedHoliday(14, 2, "Lễ Tình nhân (Valentine)", false),
        FixedHoliday(8, 3, "Quốc tế Phụ nữ", false),
        FixedHoliday(30, 4, "Ngày Giải phóng miền Nam", true),
        FixedHoliday(1, 5, "Quốc tế Lao động", true),
        FixedHoliday(1, 6, "Quốc tế Thiếu nhi", false),
        FixedHoliday(2, 9, "Quốc khánh Việt Nam", true),
        FixedHoliday(20, 10, "Ngày Phụ nữ Việt Nam", false),
        FixedHoliday(20, 11, "Ngày Nhà giáo Việt Nam", false),
        FixedHoliday(22, 12, "Ngày thành lập QĐND VN", false),
        FixedHoliday(24, 12, "Đêm Giáng sinh", false),
        FixedHoliday(25, 12, "Lễ Giáng sinh", false)
    )

    private val lunarHolidays = listOf(
        FixedHoliday(1, 1, "Mùng 1 Tết Nguyên Đán", true),
        FixedHoliday(2, 1, "Mùng 2 Tết Nguyên Đán", true),
        FixedHoliday(3, 1, "Mùng 3 Tết Nguyên Đán", true),
        FixedHoliday(15, 1, "Rằm tháng Giêng (Tết Nguyên Tiêu)", false),
        FixedHoliday(10, 3, "Giỗ Tổ Hùng Vương", true),
        FixedHoliday(15, 4, "Lễ Phật Đản", false),
        FixedHoliday(5, 5, "Tết Đoan Ngọ", false),
        FixedHoliday(15, 7, "Lễ Vu Lan", false),
        FixedHoliday(15, 8, "Tết Trung Thu", false),
        FixedHoliday(23, 12, "Ông Công Ông Táo", false)
    )

    fun getHolidaysOn(
        date: LocalDate,
        showSolar: Boolean = true,
        showLunar: Boolean = true
    ): List<VietnameseHoliday> {
        val result = mutableListOf<VietnameseHoliday>()
        if (showSolar) {
            solarHolidays.filter { it.day == date.dayOfMonth && it.month == date.monthValue }
                .forEach { result.add(VietnameseHoliday(it.name, isLunar = false, isPublicHoliday = it.isPublic)) }
        }
        if (showLunar) {
            val lunar = LunarCalendarEngine.solarToLunar(date)
            if (!lunar.isLeapMonth) {
                lunarHolidays.filter { it.day == lunar.day && it.month == lunar.month }
                    .forEach { result.add(VietnameseHoliday(it.name, isLunar = true, isPublicHoliday = it.isPublic)) }
            }
            if (LunarCalendarEngine.isLastDayOfLunarYear(date)) {
                result.add(VietnameseHoliday("Giao thừa (Tất niên)", isLunar = true, isPublicHoliday = true))
            }
        }
        return result
    }

    fun getNextHoliday(
        fromDate: LocalDate,
        showSolar: Boolean = true,
        showLunar: Boolean = true,
        maxLookaheadDays: Int = 180
    ): Pair<VietnameseHoliday, Long>? {
        for (offset in 0..maxLookaheadDays) {
            val d = fromDate.plusDays(offset.toLong())
            val holidays = getHolidaysOn(d, showSolar, showLunar)
            if (holidays.isNotEmpty()) {
                val primary = holidays.firstOrNull { it.isPublicHoliday } ?: holidays.first()
                return primary to ChronoUnit.DAYS.between(fromDate, d)
            }
        }
        return null
    }
}
