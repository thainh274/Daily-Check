package com.thainh.daily.check.core.common

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Formatters {

    private val vnSymbols = DecimalFormatSymbols(Locale.forLanguageTag("vi-VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val currencyFormat = DecimalFormat("#,###", vnSymbols)

    val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    val monthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/yyyy")

    fun formatVnd(amount: Long, showSign: Boolean = false): String {
        val formatted = currencyFormat.format(abs(amount))
        val prefix = when {
            amount < 0 -> "-"
            showSign && amount > 0 -> "+"
            else -> ""
        }
        return "$prefix$formatted ₫"
    }

    fun formatCompactVnd(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> String.format(Locale.US, "%s%.1fB", sign, absVal / 1_000_000_000.0)
            absVal >= 1_000_000L -> String.format(Locale.US, "%s%.1fM", sign, absVal / 1_000_000.0)
            absVal >= 1_000L -> String.format(Locale.US, "%s%.0fK", sign, absVal / 1_000.0)
            else -> "$sign$absVal"
        }
    }

    fun formatMinutesAsHours(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)
    fun formatTime(time: LocalTime): String = time.format(timeFormatter)
    fun formatYearMonth(ym: YearMonth): String = ym.format(monthYearFormatter)

    fun formatEpochMillisDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)

    fun formatEpochMillisDateTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime().format(dateTimeFormatter)

    fun formatEpochMillisTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

    fun localDateTimeToMillis(date: LocalDate, time: LocalTime): Long =
        LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun parseDateOrNull(iso: String?): LocalDate? =
        runCatching { iso?.let { LocalDate.parse(it) } }.getOrNull()

    fun parseTimeOrNull(iso: String?): LocalTime? =
        runCatching { iso?.let { LocalTime.parse(it) } }.getOrNull()
}
