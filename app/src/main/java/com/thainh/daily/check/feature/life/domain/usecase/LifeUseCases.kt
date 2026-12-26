package com.thainh.daily.check.feature.life.domain.usecase

import com.thainh.daily.check.feature.calendar.domain.model.CalendarEvent
import com.thainh.daily.check.feature.calendar.domain.usecase.MatchCalendarEventOnDateUseCase
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyEvent
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.life.domain.model.BudgetAlertLevel
import com.thainh.daily.check.feature.life.domain.model.CategorySpend
import com.thainh.daily.check.feature.life.domain.model.ExpenseTransaction
import com.thainh.daily.check.feature.life.domain.model.MonthlyExpenseSummary
import com.thainh.daily.check.feature.life.domain.model.ScheduleItem
import com.thainh.daily.check.feature.life.domain.model.ScheduleKind
import com.thainh.daily.check.feature.life.domain.model.TimelineEntry
import com.thainh.daily.check.feature.life.domain.model.TimelineSource
import com.thainh.daily.check.feature.life.domain.model.TransactionType
import com.thainh.daily.check.feature.life.domain.model.UnifiedTimelineItem
import java.time.LocalDate
import javax.inject.Inject

class BuildDailyTimelineUseCase @Inject constructor(
    private val matchCalendarEvent: MatchCalendarEventOnDateUseCase
) {
    operator fun invoke(
        date: LocalDate,
        manualEntries: List<TimelineEntry>,
        schedulesForDay: List<ScheduleItem>,
        attendance: AttendanceRecord?,
        companyEvents: List<CompanyEvent>,
        tasks: List<CompanyTask>,
        interviewRounds: List<Pair<String, InterviewRound>>,
        calendarEvents: List<CalendarEvent>
    ): List<UnifiedTimelineItem> {
        val result = mutableListOf<UnifiedTimelineItem>()

        manualEntries.forEach { e ->
            result.add(
                UnifiedTimelineItem(
                    key = "manual_${e.id}",
                    startTime = e.startTime,
                    endTime = e.endTime,
                    title = e.title,
                    subtitle = e.note,
                    source = TimelineSource.MANUAL,
                    isDone = e.isDone,
                    editableEntry = e
                )
            )
        }

        schedulesForDay.forEach { s ->
            result.add(
                UnifiedTimelineItem(
                    key = "sched_${s.id}",
                    startTime = s.startTime,
                    endTime = s.endTime,
                    title = s.title,
                    subtitle = listOf(s.place, s.person).filter { it.isNotBlank() }.joinToString(" · "),
                    source = if (s.kind == ScheduleKind.CLASS) TimelineSource.CLASS else TimelineSource.WORK
                )
            )
        }

        attendance?.checkIn?.let { ci ->
            result.add(
                UnifiedTimelineItem(
                    key = "att_in_${attendance.date}",
                    startTime = ci,
                    title = "Check-in công ty",
                    subtitle = attendance.note,
                    source = TimelineSource.ATTENDANCE,
                    isDone = true
                )
            )
        }
        attendance?.checkOut?.let { co ->
            result.add(
                UnifiedTimelineItem(
                    key = "att_out_${attendance.date}",
                    startTime = co,
                    title = "Check-out công ty",
                    subtitle = attendance.note,
                    source = TimelineSource.ATTENDANCE,
                    isDone = true
                )
            )
        }

        companyEvents.forEach { ev ->
            result.add(
                UnifiedTimelineItem(
                    key = "co_ev_${ev.id}",
                    startTime = ev.startTime,
                    endTime = ev.endTime,
                    title = ev.title,
                    subtitle = ev.location.ifBlank { ev.description },
                    source = TimelineSource.COMPANY_EVENT
                )
            )
        }

        tasks.forEach { t ->
            result.add(
                UnifiedTimelineItem(
                    key = "task_${t.id}",
                    startTime = t.dueTime ?: "17:00",
                    title = t.title,
                    subtitle = t.description,
                    source = TimelineSource.TASK,
                    isDone = t.status == TaskStatus.DONE
                )
            )
        }

        interviewRounds.forEach { (company, round) ->
            result.add(
                UnifiedTimelineItem(
                    key = "iv_${round.id}",
                    startTime = round.scheduledTime,
                    title = "PV $company (${round.roundName})",
                    subtitle = round.locationOrLink.ifBlank { round.mode.key },
                    source = TimelineSource.INTERVIEW,
                    isDone = round.result.key != "PENDING"
                )
            )
        }

        calendarEvents.filter { matchCalendarEvent(it, date) }.forEach { ce ->
            result.add(
                UnifiedTimelineItem(
                    key = "cal_${ce.id}",
                    startTime = ce.remindTime,
                    title = ce.title,
                    subtitle = ce.note,
                    source = TimelineSource.CALENDAR
                )
            )
        }

        return result.sortedBy { it.startTime }
    }
}

class ComputeMonthlyExpenseSummaryUseCase @Inject constructor() {
    operator fun invoke(
        transactions: List<ExpenseTransaction>,
        budgetLimit: Long?
    ): MonthlyExpenseSummary {
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val totalExpense = expenses.sumOf { it.amount }
        val limit = (budgetLimit ?: 0L).coerceAtLeast(0L)
        val pct = if (limit > 0L) ((totalExpense.toDouble() / limit.toDouble()) * 100.0).toInt() else 0
        val alert = when {
            limit <= 0L -> BudgetAlertLevel.NONE
            totalExpense >= limit -> BudgetAlertLevel.EXCEEDED_100
            pct >= 80 -> BudgetAlertLevel.WARNING_80
            else -> BudgetAlertLevel.NONE
        }

        val byCategory = expenses
            .groupBy { it.categoryName to it.categoryColorHex }
            .map { (key, list) ->
                CategorySpend(
                    categoryName = key.first.ifBlank { "Khác" },
                    colorHex = key.second,
                    amount = list.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.amount }

        return MonthlyExpenseSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = totalIncome - totalExpense,
            budgetLimit = limit,
            budgetPercent = pct,
            budgetAlert = alert,
            byCategory = byCategory
        )
    }
}
