package com.thainh.daily.check.feature.company.domain.usecase

import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.feature.company.domain.model.AdjustmentType
import com.thainh.daily.check.feature.company.domain.model.AttendanceDayType
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.MonthlyAttendanceStats
import com.thainh.daily.check.feature.company.domain.model.OtType
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import com.thainh.daily.check.feature.company.domain.model.SalaryBreakdown
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.roundToLong

class ComputeAttendanceStatsUseCase @Inject constructor() {

    fun isLate(record: AttendanceRecord, shift: WorkShiftConfig): Int {
        if (record.dayType != AttendanceDayType.WORK) return 0
        val checkIn = Formatters.parseTimeOrNull(record.checkIn) ?: return 0
        val shiftStart = Formatters.parseTimeOrNull(shift.startTime) ?: return 0
        val diff = ChronoUnit.MINUTES.between(shiftStart, checkIn).toInt()
        return if (diff > shift.lateGraceMinutes) diff else 0
    }

    fun workedMinutes(record: AttendanceRecord, shift: WorkShiftConfig): Int {
        val ci = Formatters.parseTimeOrNull(record.checkIn) ?: return 0
        val co = Formatters.parseTimeOrNull(record.checkOut) ?: return 0
        val shiftStart = Formatters.parseTimeOrNull(shift.startTime)
        val shiftEnd = Formatters.parseTimeOrNull(shift.endTime)
        val isNightShift = shiftStart != null && shiftEnd != null && shiftEnd.isBefore(shiftStart)
        var raw = ChronoUnit.MINUTES.between(ci, co).toInt()
        if (raw <= 0 && isNightShift) {
            raw += 24 * 60
        }
        if (raw <= 0) return 0
        val deductBreak = if (raw > 300) shift.lunchBreakMinutes.coerceAtLeast(0) else 0
        return (raw - deductBreak).coerceAtLeast(0)
    }

    operator fun invoke(records: List<AttendanceRecord>, shift: WorkShiftConfig): MonthlyAttendanceStats {
        var workDays = 0
        var paidLeave = 0
        var unpaidLeave = 0
        var holidays = 0
        var totalOt = 0
        var lateCount = 0
        var totalWorked = 0

        for (r in records) {
            when (r.dayType) {
                AttendanceDayType.WORK -> {
                    workDays++
                    if (isLate(r, shift) > 0) lateCount++
                    totalWorked += workedMinutes(r, shift)
                }
                AttendanceDayType.PAID_LEAVE -> paidLeave++
                AttendanceDayType.UNPAID_LEAVE -> unpaidLeave++
                AttendanceDayType.HOLIDAY -> holidays++
                AttendanceDayType.OFF -> Unit
            }
            totalOt += r.otMinutes.coerceAtLeast(0)
        }

        return MonthlyAttendanceStats(
            workDays = workDays,
            paidLeaveDays = paidLeave,
            unpaidLeaveDays = unpaidLeave,
            holidayDays = holidays,
            totalOtMinutes = totalOt,
            lateCount = lateCount,
            totalWorkedMinutes = totalWorked
        )
    }
}

/**
 * Pure Kotlin Vietnam 2026 Salary & Personal Income Tax calculator:
 * - Standard day rate = baseSalary / standardWorkDays
 * - Standard hour rate = dayRate / standardHoursPerDay
 * - OT pay with 150% / 200% / 300% multipliers; excess above 100% is PIT-exempt per VN law
 * - Employee mandatory insurance: BHXH 8% + BHYT 1.5% + BHTN 1% capped at insuranceCap (2026: 50.6M)
 * - Personal deduction (2026: 15.5M) + dependent deduction (2026: 6.2M x dependents)
 * - 5-bracket progressive PIT table (2026):
 *   <= 5M: 5% | 5M-10M: 10% | 10M-25M: 20% | 25M-50M: 30% | > 50M: 35%
 */
class CalculateSalaryUseCase @Inject constructor() {

    operator fun invoke(
        yearMonth: String,
        config: SalaryConfig,
        records: List<AttendanceRecord>,
        adjustments: List<SalaryAdjustment>
    ): SalaryBreakdown {
        val stdDays = config.standardWorkDays.coerceAtLeast(1)
        val stdHours = config.standardHoursPerDay.coerceAtLeast(1)

        val paidDays = records.count {
            it.dayType == AttendanceDayType.WORK ||
                it.dayType == AttendanceDayType.PAID_LEAVE ||
                it.dayType == AttendanceDayType.HOLIDAY
        }
        // If user hasn't logged attendance yet in this month, estimate using full standard days so preview is meaningful
        val effectivePaidDays = if (records.isEmpty()) stdDays else paidDays

        val dayRate = config.baseSalary.toDouble() / stdDays.toDouble()
        val hourRate = dayRate / stdHours.toDouble()

        val workSalary = (dayRate * effectivePaidDays).roundToLong()

        var otTotalDouble = 0.0
        var otExemptDouble = 0.0
        for (r in records) {
            if (r.otMinutes <= 0) continue
            val hours = r.otMinutes / 60.0
            val mult = when (r.otType) {
                OtType.WEEKDAY -> config.otWeekdayMultiplier
                OtType.WEEKEND -> config.otWeekendMultiplier
                OtType.HOLIDAY -> config.otHolidayMultiplier
            }
            otTotalDouble += hourRate * hours * mult
            otExemptDouble += hourRate * hours * (mult - 1.0).coerceAtLeast(0.0)
        }
        val otSalary = otTotalDouble.roundToLong()
        val otTaxExemptPart = otExemptDouble.roundToLong()

        val totalBonus = adjustments.filter { it.type == AdjustmentType.BONUS }.sumOf { it.amount }
        val otherDeductions = adjustments.filter { it.type == AdjustmentType.DEDUCTION }.sumOf { it.amount }

        val grossSalary = workSalary + otSalary + config.taxableAllowance + config.taxExemptAllowance + totalBonus

        val insuranceBase = config.insuranceSalary.coerceIn(0L, config.insuranceCap)
        val bhxh = (insuranceBase * config.bhxhRate).roundToLong()
        val bhyt = (insuranceBase * config.bhytRate).roundToLong()
        val bhtn = (insuranceBase * config.bhtnRate).roundToLong()
        val totalInsurance = bhxh + bhyt + bhtn

        val totalDependentDeduction = config.dependentDeduction * config.dependentsCount.coerceAtLeast(0)
        val taxableIncome = (
            grossSalary -
                config.taxExemptAllowance -
                otTaxExemptPart -
                totalInsurance -
                config.personalDeduction -
                totalDependentDeduction
            ).coerceAtLeast(0L)

        val pitTax = calculateVietnam2026Pit(taxableIncome)
        val netSalary = (grossSalary - totalInsurance - pitTax - otherDeductions).coerceAtLeast(0L)

        return SalaryBreakdown(
            yearMonth = yearMonth,
            paidWorkDays = effectivePaidDays,
            standardWorkDays = stdDays,
            workSalary = workSalary,
            otSalary = otSalary,
            otTaxExemptPart = otTaxExemptPart,
            taxableAllowance = config.taxableAllowance,
            taxExemptAllowance = config.taxExemptAllowance,
            totalBonus = totalBonus,
            grossSalary = grossSalary,
            insuranceBase = insuranceBase,
            bhxh = bhxh,
            bhyt = bhyt,
            bhtn = bhtn,
            totalInsurance = totalInsurance,
            personalDeduction = config.personalDeduction,
            dependentDeduction = totalDependentDeduction,
            taxableIncome = taxableIncome,
            pitTax = pitTax,
            otherDeductions = otherDeductions,
            netSalary = netSalary
        )
    }

    companion object {
        /**
         * Vietnam 2026 5-bracket progressive PIT calculation (monthly taxable income in VND).
         */
        fun calculateVietnam2026Pit(taxableIncome: Long): Long {
            if (taxableIncome <= 0L) return 0L
            val brackets = listOf(
                5_000_000L to 0.05,
                10_000_000L to 0.10,
                25_000_000L to 0.20,
                50_000_000L to 0.30,
                Long.MAX_VALUE to 0.35
            )
            var previousLimit = 0L
            var tax = 0.0
            for ((limit, rate) in brackets) {
                if (taxableIncome <= previousLimit) break
                val slice = (minOf(taxableIncome, limit) - previousLimit).coerceAtLeast(0L)
                tax += slice * rate
                previousLimit = limit
            }
            return tax.roundToLong()
        }
    }
}
