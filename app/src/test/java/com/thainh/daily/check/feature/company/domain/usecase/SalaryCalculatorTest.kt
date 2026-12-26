package com.thainh.daily.check.feature.company.domain.usecase

import com.thainh.daily.check.core.database.dao.CompanyDao
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.datastore.AppSettings
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.company.data.repository.CompanyRepositoryImpl
import com.thainh.daily.check.feature.company.domain.model.AdjustmentType
import com.thainh.daily.check.feature.company.domain.model.AttendanceDayType
import com.thainh.daily.check.feature.company.domain.model.AttendanceRecord
import com.thainh.daily.check.feature.company.domain.model.CompanyTask
import com.thainh.daily.check.feature.company.domain.model.OtType
import com.thainh.daily.check.feature.company.domain.model.SalaryAdjustment
import com.thainh.daily.check.feature.company.domain.model.TaskStatus
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.company.presentation.CompanyViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SalaryCalculatorTest {

    private val testDispatcher = StandardTestDispatcher()
    private val calculateSalary = CalculateSalaryUseCase()
    private val attendanceStats = ComputeAttendanceStatsUseCase()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun vietnam2026PitBrackets_computedAccuratelyAtEveryBoundary() {
        assertEquals(0L, CalculateSalaryUseCase.calculateVietnam2026Pit(-100L))
        assertEquals(0L, CalculateSalaryUseCase.calculateVietnam2026Pit(0L))
        assertEquals(250_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(5_000_000L))
        assertEquals(750_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(10_000_000L))
        assertEquals(3_750_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(25_000_000L))
        assertEquals(11_250_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(50_000_000L))
        assertEquals(14_750_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(60_000_000L))
        assertEquals(28_750_000L, CalculateSalaryUseCase.calculateVietnam2026Pit(100_000_000L))
    }

    @Test
    fun fullSalaryBreakdown_withInsuranceCapDependentsAllOtTypesAndBonus() {
        val config = SalaryConfig(
            baseSalary = 60_000_000L,
            insuranceSalary = 60_000_000L, // capped at 50,600,000 (2026)
            standardWorkDays = 20,
            standardHoursPerDay = 8,
            taxableAllowance = 1_000_000L,
            taxExemptAllowance = 730_000L,
            dependentsCount = 1,
            personalDeduction = 15_500_000L,
            dependentDeduction = 6_200_000L,
            insuranceCap = 50_600_000L
        )
        // Day rate = 3M, Hour rate = 375,000
        // 18 WORK + 1 PAID_LEAVE + 1 HOLIDAY = 20 paid days; 1 UNPAID_LEAVE + 1 OFF = 0 paid
        val records = (1..18).map { d ->
            AttendanceRecord(
                date = LocalDate.of(2026, 12, d),
                dayType = AttendanceDayType.WORK,
                otMinutes = when (d) {
                    1 -> 60  // 1h weekday (150%) = 562,500 (exempt 187,500)
                    2 -> 120 // 2h weekend (200%) = 1,500,000 (exempt 750,000)
                    3 -> 60  // 1h holiday (300%) = 1,125,000 (exempt 750,000)
                    else -> 0
                },
                otType = when (d) {
                    2 -> OtType.WEEKEND
                    3 -> OtType.HOLIDAY
                    else -> OtType.WEEKDAY
                }
            )
        } + listOf(
            AttendanceRecord(date = LocalDate.of(2026, 12, 19), dayType = AttendanceDayType.PAID_LEAVE),
            AttendanceRecord(date = LocalDate.of(2026, 12, 20), dayType = AttendanceDayType.HOLIDAY),
            AttendanceRecord(date = LocalDate.of(2026, 12, 21), dayType = AttendanceDayType.UNPAID_LEAVE),
            AttendanceRecord(date = LocalDate.of(2026, 12, 22), dayType = AttendanceDayType.OFF)
        )
        val adjustments = listOf(
            SalaryAdjustment(yearMonth = "2026-12", type = AdjustmentType.BONUS, title = "KPI", amount = 2_000_000L),
            SalaryAdjustment(yearMonth = "2026-12", type = AdjustmentType.DEDUCTION, title = "Quỹ", amount = 200_000L)
        )

        val result = calculateSalary("2026-12", config, records, adjustments)

        assertEquals(20, result.paidWorkDays)
        assertEquals(60_000_000L, result.workSalary)
        assertEquals(3_187_500L, result.otSalary)
        assertEquals(1_687_500L, result.otTaxExemptPart)
        assertEquals(50_600_000L, result.insuranceBase)
        assertEquals(5_313_000L, result.totalInsurance)
        assertEquals(
            result.grossSalary - result.totalInsurance - result.pitTax - 200_000L,
            result.netSalary
        )
    }

    @Test
    fun salaryEdgeCases_zeroConfigEmptyRecordsAndExcessiveDeductionsNeverCrashOrGoNegative() {
        // Empty records estimates full standard days
        val cfg = SalaryConfig(baseSalary = 22_000_000L, insuranceSalary = 10_000_000L, standardWorkDays = 22)
        val preview = calculateSalary("2026-12", cfg, emptyList(), emptyList())
        assertEquals(22, preview.paidWorkDays)
        assertEquals(22_000_000L, preview.workSalary)

        // Zero base salary, zero standard days, huge deduction -> Net clamped to 0
        val zeroCfg = SalaryConfig(baseSalary = 0L, insuranceSalary = 0L, standardWorkDays = 0, standardHoursPerDay = 0, dependentsCount = -2, taxExemptAllowance = 0L)
        val res = calculateSalary(
            "2026-12",
            zeroCfg,
            emptyList(),
            listOf(SalaryAdjustment(yearMonth = "2026-12", type = AdjustmentType.DEDUCTION, title = "Fine", amount = 5_000_000L))
        )
        assertEquals(0L, res.netSalary)
        assertEquals(0L, res.pitTax)
        assertEquals(0L, res.totalInsurance)
    }

    @Test
    fun attendanceStats_dayShiftGraceShortShiftInvalidOrderAndNightShift() {
        val dayShift = WorkShiftConfig(startTime = "08:30", endTime = "17:30", lunchBreakMinutes = 90, lateGraceMinutes = 15)
        // Exactly at grace period (15 min) = on time; 16 min = late
        val exactGrace = AttendanceRecord(date = LocalDate.of(2026, 12, 1), checkIn = "08:45", checkOut = "17:30")
        val oneMinOver = AttendanceRecord(date = LocalDate.of(2026, 12, 2), checkIn = "08:46", checkOut = "12:00") // <5h -> no break deducted
        val badOrder = AttendanceRecord(date = LocalDate.of(2026, 12, 3), checkIn = "17:00", checkOut = "08:00")

        assertEquals(0, attendanceStats.isLate(exactGrace, dayShift))
        assertEquals(16, attendanceStats.isLate(oneMinOver, dayShift))
        assertEquals(435, attendanceStats.workedMinutes(exactGrace, dayShift)) // 525 - 90 = 435
        assertEquals(194, attendanceStats.workedMinutes(oneMinOver, dayShift)) // 194 min (<300 -> no break)
        assertEquals(0, attendanceStats.workedMinutes(badOrder, dayShift))

        // Night shift: 22:00 -> 06:00 (8h = 480m, 60m break -> 420m standard)
        val nightShift = WorkShiftConfig(startTime = "22:00", endTime = "06:00", lunchBreakMinutes = 60)
        assertTrue(nightShift.isNightShift())
        assertEquals(420, nightShift.standardWorkMinutesPerDay())
        val nightRecord = AttendanceRecord(date = LocalDate.of(2026, 12, 4), checkIn = "22:00", checkOut = "06:30")
        assertEquals(450, attendanceStats.workedMinutes(nightRecord, nightShift)) // 510 - 60 = 450
    }

    @Test
    fun quickCheckOut_computesOtWithCustomBreakAndWeekendClassification() = runTest {
        val dao = mockk<CompanyDao>(relaxed = true)
        val scheduler = mockk<ReminderScheduler>(relaxed = true)
        val repo = CompanyRepositoryImpl(dao, scheduler)

        // Saturday 2026-12-26, checked in 08:30, checks out 19:00 with 90m break, standard 450m -> net = 630 - 90 = 540 -> OT = 90m WEEKEND
        coEvery { dao.getAttendanceByDate("2026-12-26") } returns AttendanceEntity(
            id = 5, date = "2026-12-26", checkIn = "08:30", dayType = "PAID_LEAVE"
        )
        val slot = slot<AttendanceEntity>()
        coEvery { dao.upsertAttendance(capture(slot)) } returns 5L

        repo.quickCheckOut(
            date = LocalDate.of(2026, 12, 26),
            time = "19:00",
            standardWorkMinutes = 450,
            lunchBreakMinutes = 90,
            isNightShift = false
        )

        assertEquals("WORK", slot.captured.dayType)
        assertEquals("19:00", slot.captured.checkOut)
        assertEquals(90, slot.captured.otMinutes)
        assertEquals("WEEKEND", slot.captured.otType)
    }

    @Test
    fun companyViewModel_filtersAndTogglesTasks() = runTest {
        val tasksFlow = MutableStateFlow(
            listOf(
                CompanyTask(id = 1, title = "Fix bug", status = TaskStatus.TODO),
                CompanyTask(id = 2, title = "Deploy", status = TaskStatus.DONE)
            )
        )
        val repo = mockk<CompanyRepository>(relaxed = true)
        every { repo.observeAttendance(any()) } returns flowOf(emptyList())
        every { repo.observeAttendanceForDate(any()) } returns flowOf(null)
        every { repo.observeAdjustments(any()) } returns flowOf(emptyList())
        every { repo.observeCompanyEvents() } returns flowOf(emptyList())
        every { repo.observeTasks() } returns tasksFlow
        coEvery { repo.getAttendanceOnce(any()) } returns emptyList()
        coEvery { repo.getAdjustmentsOnce(any()) } returns emptyList()

        val settingsStore = mockk<SettingsDataStore>(relaxed = true)
        every { settingsStore.settingsFlow } returns flowOf(AppSettings())
        coEvery { settingsStore.getSettingsOnce() } returns AppSettings()

        val vm = CompanyViewModel(repo, settingsStore, attendanceStats, calculateSalary)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { vm.filteredTasks.collect() }
        advanceUntilIdle()

        assertEquals(2, vm.filteredTasks.value.size)
        vm.setTaskFilter(TaskStatus.TODO)
        advanceUntilIdle()
        assertEquals(1, vm.filteredTasks.value.size)
        assertEquals("Fix bug", vm.filteredTasks.value.first().title)

        val savedSlot = slot<CompanyTask>()
        coEvery { repo.saveTask(capture(savedSlot)) } returns 1L
        vm.toggleTaskDone(tasksFlow.value.first())
        advanceUntilIdle()
        assertEquals(TaskStatus.DONE, savedSlot.captured.status)
        assertNotNull(savedSlot.captured.completedAt)
        coVerify { repo.saveTask(any()) }

        job.cancel()
    }
}
