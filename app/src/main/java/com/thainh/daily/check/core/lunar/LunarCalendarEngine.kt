package com.thainh.daily.check.core.lunar

import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeapMonth: Boolean
) {
    fun shortLabel(): String = if (day == 1) {
        if (isLeapMonth) "1/${month}N" else "1/$month"
    } else {
        "$day"
    }
}

/**
 * Pure Kotlin Vietnamese Lunar Calendar engine based on Ho Ngoc Duc's astronomical algorithm
 * using Vietnam timezone (UTC+7). Zero Android dependencies — 100% JVM unit testable.
 */
object LunarCalendarEngine {

    private const val VN_TIMEZONE = 7.0
    private val solarToLunarCache = ConcurrentHashMap<Long, LunarDate>()

    private val CAN = arrayOf(
        "Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý"
    )
    private val CHI = arrayOf(
        "Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"
    )
    private val HOUR_RANGES = arrayOf(
        "Tý (23-1h)", "Sửu (1-3h)", "Dần (3-5h)", "Mão (5-7h)",
        "Thìn (7-9h)", "Tỵ (9-11h)", "Ngọ (11-13h)", "Mùi (13-15h)",
        "Thân (15-17h)", "Dậu (17-19h)", "Tuất (19-21h)", "Hợi (21-23h)"
    )

    // Traditional Vietnamese auspicious hour indices per day Chi (0=Tý .. 11=Hợi)
    private val AUSPICIOUS_BY_DAY_CHI = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),   // Tý, Ngọ -> Tý, Sửu, Mão, Ngọ, Thân, Dậu
        intArrayOf(2, 3, 5, 8, 10, 11), // Sửu, Mùi -> Dần, Mão, Tỵ, Thân, Tuất, Hợi
        intArrayOf(0, 1, 4, 5, 7, 10),  // Dần, Thân -> Tý, Sửu, Thìn, Tỵ, Mùi, Tuất
        intArrayOf(0, 2, 3, 6, 7, 9),   // Mão, Dậu -> Tý, Dần, Mão, Ngọ, Mùi, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),  // Thìn, Tuất -> Dần, Thìn, Tỵ, Thân, Dậu, Hợi
        intArrayOf(1, 4, 6, 7, 10, 11)  // Tỵ, Hợi -> Sửu, Thìn, Ngọ, Mùi, Tuất, Hợi
    )

    private val SOLAR_TERMS = arrayOf(
        "Xuân Phân", "Thanh Minh", "Cốc Vũ", "Lập Hạ", "Tiểu Mãn", "Mang Chủng",
        "Hạ Chí", "Tiểu Thử", "Đại Thử", "Lập Thu", "Xử Thử", "Bạch Lộ",
        "Thu Phân", "Hàn Lộ", "Sương Giáng", "Lập Đông", "Tiểu Tuyết", "Đại Tuyết",
        "Đông Chí", "Tiểu Hàn", "Đại Hàn", "Lập Xuân", "Vũ Thuỷ", "Kinh Trập"
    )

    fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    fun jdToDate(jd: Int): LocalDate {
        val a: Int
        val b: Int
        val c: Int
        if (jd > 2299160) {
            a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return LocalDate.of(year, month, day)
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltaT = when {
            t < -11 -> 0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
            else -> -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltaT
    }

    private fun sunLongitude(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = (l0 + dl) * dr
        l -= PI * 2 * floor(l / (PI * 2))
        return l
    }

    private fun getSunLongitudeSector(dayNumber: Int, timeZone: Double = VN_TIMEZONE): Int {
        return floor(sunLongitude(dayNumber - 0.5 - timeZone / 24.0) / PI * 6.0).toInt()
    }

    private fun getNewMoonDay(k: Int, timeZone: Double = VN_TIMEZONE): Int {
        return floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()
    }

    private fun getLunarMonth11(yy: Int, timeZone: Double = VN_TIMEZONE): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / 29.530588853).toInt()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitudeSector(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, timeZone: Double = VN_TIMEZONE): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitudeSector(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun solarToLunar(date: LocalDate): LunarDate {
        val key = date.toEpochDay()
        solarToLunarCache[key]?.let { return it }
        if (solarToLunarCache.size > 1200) {
            solarToLunarCache.clear()
        }
        return solarToLunar(date.dayOfMonth, date.monthValue, date.year).also {
            solarToLunarCache[key] = it
        }
    }

    fun solarToLunar(dd: Int, mm: Int, yy: Int, timeZone: Double = VN_TIMEZONE): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, timeZone)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, timeZone)
        }
        var a11 = getLunarMonth11(yy, timeZone)
        var b11 = a11
        val lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, timeZone)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, timeZone)
        }
        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth -= 12
        }
        if (lunarMonth >= 11 && diff < 4) {
            return LunarDate(lunarDay, lunarMonth, lunarYear - 1, lunarLeap)
        }
        return LunarDate(lunarDay, lunarMonth, lunarYear, lunarLeap)
    }

    fun lunarToSolar(
        lunarDay: Int,
        lunarMonth: Int,
        lunarYear: Int,
        lunarLeap: Boolean = false,
        timeZone: Double = VN_TIMEZONE
    ): LocalDate? {
        val a11: Int
        val b11: Int
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, timeZone)
            b11 = getLunarMonth11(lunarYear, timeZone)
        } else {
            a11 = getLunarMonth11(lunarYear, timeZone)
            b11 = getLunarMonth11(lunarYear + 1, timeZone)
        }
        val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toInt()
        var off = lunarMonth - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (lunarLeap && lunarMonth != leapMonth) {
                // Target year doesn't have this leap month -> fallback to regular month
                return lunarToSolar(lunarDay, lunarMonth, lunarYear, false, timeZone)
            } else if (lunarLeap || off >= leapOff) {
                off += 1
            }
        } else if (lunarLeap) {
            return lunarToSolar(lunarDay, lunarMonth, lunarYear, false, timeZone)
        }
        val monthStart = getNewMoonDay(k + off, timeZone)
        val nextMonthStart = getNewMoonDay(k + off + 1, timeZone)
        val maxDayInMonth = (nextMonthStart - monthStart).coerceAtLeast(29)
        val clampedDay = lunarDay.coerceIn(1, maxDayInMonth)
        return jdToDate(monthStart + clampedDay - 1)
    }

    fun isLastDayOfLunarYear(date: LocalDate): Boolean {
        val lunarToday = solarToLunar(date)
        val lunarTomorrow = solarToLunar(date.plusDays(1))
        return lunarToday.month == 12 && lunarTomorrow.month == 1 && lunarTomorrow.day == 1
    }

    fun canChiYear(lunarYear: Int): String {
        val can = CAN[(lunarYear + 6) % 10]
        val chi = CHI[(lunarYear + 8) % 12]
        return "$can $chi"
    }

    fun canChiMonth(lunarMonth: Int, lunarYear: Int): String {
        val canIdx = ((lunarYear * 12 + lunarMonth + 3) % 10 + 10) % 10
        val chiIdx = ((lunarMonth + 1) % 12 + 12) % 12
        return "${CAN[canIdx]} ${CHI[chiIdx]}"
    }

    fun canChiDay(date: LocalDate): String {
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val can = CAN[(jd + 9) % 10]
        val chi = CHI[(jd + 1) % 12]
        return "$can $chi"
    }

    fun auspiciousHours(date: LocalDate): List<String> {
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val dayChi = (jd + 1) % 12
        val indices = AUSPICIOUS_BY_DAY_CHI[dayChi % 6]
        return indices.map { HOUR_RANGES[it] }
    }

    fun solarTerm(date: LocalDate): String {
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val deg = sunLongitude(jd + 0.5 - VN_TIMEZONE / 24.0) * 180.0 / PI
        val index = (floor(deg / 15.0).toInt() % 24 + 24) % 24
        return SOLAR_TERMS[index]
    }
}
