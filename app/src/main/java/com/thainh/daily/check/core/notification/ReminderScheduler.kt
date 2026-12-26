package com.thainh.daily.check.core.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.database.AppDatabase
import com.thainh.daily.check.core.database.entity.CalendarEventEntity
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.lunar.LunarCalendarEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val settingsDataStore: SettingsDataStore
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val scheduleMutex = Mutex()

    suspend fun rescheduleAll() = withContext(Dispatchers.Default) {
        scheduleMutex.withLock {
            rescheduleAllLocked()
        }
    }

    private suspend fun rescheduleAllLocked() {
        val settings = settingsDataStore.getSettingsOnce()
        if (!settings.notificationsEnabled) return

        val now = LocalDateTime.now()

        // 1. Calendar events & death anniversaries
        db.calendarEventDao().getAllOnce().filter { it.enabled }.forEach { event ->
            val nextTrigger = computeNextCalendarTrigger(event, now) ?: return@forEach
            val body = if (event.dateType == "LUNAR") {
                "Âm lịch ${event.day}/${event.month} · ${event.note.ifBlank { event.title }}"
            } else {
                "Dương lịch ${event.day}/${event.month} · ${event.note.ifBlank { event.title }}"
            }
            scheduleExactOrWindow(
                requestCode = 10_000 + event.id.toInt(),
                triggerAtMillis = nextTrigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                channelId = NotificationHelper.CHANNEL_CALENDAR,
                title = event.title,
                body = body
            )
        }

        // 2. Work shift Check-in & Check-out reminders
        if (settings.workShift.remindCheckInOut) {
            val startT = Formatters.parseTimeOrNull(settings.workShift.startTime) ?: LocalTime.of(8, 30)
            val endT = Formatters.parseTimeOrNull(settings.workShift.endTime) ?: LocalTime.of(17, 30)
            val nextWorkDay = findNextWorkDay(now.toLocalDate(), settings.workShift.workDaysMask)
            val checkInTarget = LocalDateTime.of(nextWorkDay, startT.minusMinutes(10))
            val adjustedIn = if (checkInTarget.isAfter(now)) checkInTarget else LocalDateTime.of(
                findNextWorkDay(nextWorkDay.plusDays(1), settings.workShift.workDaysMask), startT.minusMinutes(10)
            )
            scheduleExactOrWindow(
                requestCode = 20_001,
                triggerAtMillis = adjustedIn.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                channelId = NotificationHelper.CHANNEL_ATTENDANCE,
                title = "Nhắc chấm công vào ca",
                body = "Đến giờ Check-in (${settings.workShift.startTime}) tại Daily Check"
            )

            val checkOutTarget = LocalDateTime.of(nextWorkDay, endT)
            val adjustedOut = if (checkOutTarget.isAfter(now)) checkOutTarget else LocalDateTime.of(
                findNextWorkDay(nextWorkDay.plusDays(1), settings.workShift.workDaysMask), endT
            )
            scheduleExactOrWindow(
                requestCode = 20_002,
                triggerAtMillis = adjustedOut.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                channelId = NotificationHelper.CHANNEL_ATTENDANCE,
                title = "Nhắc chấm công tan ca",
                body = "Đừng quên Check-out (${settings.workShift.endTime}) hôm nay!"
            )
        }

        // 3. Company events
        db.companyDao().getAllCompanyEventsOnce().forEach { ev ->
            val d = Formatters.parseDateOrNull(ev.date) ?: return@forEach
            val t = Formatters.parseTimeOrNull(ev.startTime) ?: LocalTime.of(9, 0)
            val trigger = LocalDateTime.of(d, t).minusMinutes(ev.remindMinutesBefore.toLong())
            if (trigger.isAfter(now)) {
                scheduleExactOrWindow(
                    requestCode = 30_000 + ev.id.toInt(),
                    triggerAtMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    channelId = NotificationHelper.CHANNEL_TASK,
                    title = ev.title,
                    body = "${ev.startTime} · ${ev.location.ifBlank { "Sự kiện công ty" }}"
                )
            }
        }

        // 4. Tasks with due date/time
        db.companyDao().getAllTasksOnce().filter { it.status != "DONE" && !it.dueDate.isNullOrBlank() }.forEach { task ->
            val d = Formatters.parseDateOrNull(task.dueDate) ?: return@forEach
            val t = Formatters.parseTimeOrNull(task.dueTime) ?: LocalTime.of(9, 0)
            val trigger = LocalDateTime.of(d, t)
            if (trigger.isAfter(now)) {
                scheduleExactOrWindow(
                    requestCode = 40_000 + task.id.toInt(),
                    triggerAtMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    channelId = NotificationHelper.CHANNEL_TASK,
                    title = "Hạn việc: ${task.title}",
                    body = task.description.ifBlank { "Kiểm tra tiến độ công việc của bạn" }
                )
            }
        }

        // 5. Interview rounds & expected result dates & offer deadlines
        val jobsMap = db.jobDao().getAllJobsOnce().associateBy { it.id }
        db.jobDao().getAllRoundsOnce().forEach { round ->
            val job = jobsMap[round.jobId] ?: return@forEach
            val d = Formatters.parseDateOrNull(round.scheduledDate)
            val t = Formatters.parseTimeOrNull(round.scheduledTime) ?: LocalTime.of(9, 0)
            if (d != null) {
                val oneHourBefore = LocalDateTime.of(d, t).minusHours(1)
                if (oneHourBefore.isAfter(now)) {
                    scheduleExactOrWindow(
                        requestCode = 50_000 + round.id.toInt(),
                        triggerAtMillis = oneHourBefore.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        channelId = NotificationHelper.CHANNEL_INTERVIEW,
                        title = "Phỏng vấn ${job.company} (${round.roundName})",
                        body = "${round.scheduledTime} · ${round.locationOrLink.ifBlank { round.mode }}"
                    )
                }
            }
            val resultDate = Formatters.parseDateOrNull(round.expectedResultDate)
            if (resultDate != null && round.result == "PENDING") {
                val resTrigger = LocalDateTime.of(resultDate, LocalTime.of(9, 0))
                if (resTrigger.isAfter(now)) {
                    scheduleExactOrWindow(
                        requestCode = 60_000 + round.id.toInt(),
                        triggerAtMillis = resTrigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        channelId = NotificationHelper.CHANNEL_INTERVIEW,
                        title = "Hẹn kết quả: ${job.company}",
                        body = "Kiểm tra kết quả vòng ${round.roundName} (${job.position})"
                    )
                }
            }
        }
        db.jobDao().getAllOffersOnce().filter { it.decision == "PENDING" }.forEach { offer ->
            val job = jobsMap[offer.jobId] ?: return@forEach
            val deadline = Formatters.parseDateOrNull(offer.responseDeadline) ?: return@forEach
            val trigger = LocalDateTime.of(deadline.minusDays(1), LocalTime.of(9, 0))
            if (trigger.isAfter(now)) {
                scheduleExactOrWindow(
                    requestCode = 70_000 + offer.jobId.toInt(),
                    triggerAtMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    channelId = NotificationHelper.CHANNEL_INTERVIEW,
                    title = "Sắp hết hạn Offer: ${job.company}",
                    body = "Hạn phản hồi: ${offer.responseDeadline} · ${offer.salary}"
                )
            }
        }
    }

    private fun scheduleExactOrWindow(
        requestCode: Int,
        triggerAtMillis: Long,
        channelId: String,
        title: String,
        body: String
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_CHANNEL_ID, channelId)
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, requestCode)
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }.onFailure {
                runCatching {
                    alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 10 * 60_000L, pi)
                }
            }
        } else {
            runCatching {
                alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 10 * 60_000L, pi)
            }
        }
    }

    companion object {
        fun computeNextCalendarTrigger(event: CalendarEventEntity, now: LocalDateTime): LocalDateTime? {
            val time = Formatters.parseTimeOrNull(event.remindTime) ?: LocalTime.of(8, 0)
            val remindBefore = event.remindDaysBefore.toLong().coerceAtLeast(0)

            if (event.repeatMode == "MONTHLY") {
                if (event.dateType == "SOLAR") {
                    var ym = java.time.YearMonth.from(now.toLocalDate())
                    for (i in 0..14) {
                        val candidateMonth = ym.plusMonths(i.toLong())
                        val solarDate = candidateMonth.atDay(event.day.coerceIn(1, candidateMonth.lengthOfMonth()))
                        val trigger = LocalDateTime.of(solarDate.minusDays(remindBefore), time)
                        if (trigger.isAfter(now)) return trigger
                    }
                    return null
                } else {
                    // Lunar monthly: scan next 400 days to catch every lunar month (including short 29-day months)
                    val startDate = now.toLocalDate()
                    for (offset in 0..400) {
                        val solarDate = startDate.plusDays(offset.toLong())
                        val lunar = LunarCalendarEngine.solarToLunar(solarDate)
                        val tomorrow = LunarCalendarEngine.solarToLunar(solarDate.plusDays(1))
                        val matchDay = (lunar.day == event.day) || (event.day >= 30 && lunar.day == 29 && tomorrow.day == 1)
                        if (matchDay) {
                            val trigger = LocalDateTime.of(solarDate.minusDays(remindBefore), time)
                            if (trigger.isAfter(now)) return trigger
                        }
                    }
                    return null
                }
            }

            val currentYear = now.year
            for (yearOffset in 0..2) {
                val targetYear = if (event.repeatMode == "NONE" && event.year != null) {
                    if (yearOffset > 0) return null else event.year
                } else {
                    currentYear + yearOffset
                }

                val solarDate = if (event.dateType == "LUNAR") {
                    LunarCalendarEngine.lunarToSolar(
                        lunarDay = event.day,
                        lunarMonth = event.month,
                        lunarYear = targetYear,
                        lunarLeap = event.isLeapMonth
                    )
                } else {
                    val maxDay = runCatching { LocalDate.of(targetYear, event.month, 1).lengthOfMonth() }.getOrDefault(28)
                    runCatching { LocalDate.of(targetYear, event.month, event.day.coerceIn(1, maxDay)) }.getOrNull()
                } ?: continue

                val triggerDateTime = LocalDateTime.of(solarDate.minusDays(remindBefore), time)
                if (triggerDateTime.isAfter(now)) return triggerDateTime
            }
            return null
        }

        fun findNextWorkDay(startDate: LocalDate, workDaysMask: Int): LocalDate {
            val mask = if (workDaysMask == 0) 0b0011111 else workDaysMask
            for (i in 0..7) {
                val d = startDate.plusDays(i.toLong())
                val bit = 1 shl (d.dayOfWeek.value - 1)
                if ((mask and bit) != 0) return d
            }
            return startDate
        }
    }
}
