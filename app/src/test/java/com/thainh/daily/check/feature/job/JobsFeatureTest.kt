package com.thainh.daily.check.feature.job

import com.thainh.daily.check.core.database.dao.JobDao
import com.thainh.daily.check.core.database.entity.InterviewRoundEntity
import com.thainh.daily.check.core.database.entity.JobApplicationEntity
import com.thainh.daily.check.core.database.entity.OfferEntity
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.job.data.repository.JobRepositoryImpl
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobOffer
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import com.thainh.daily.check.feature.job.presentation.JobViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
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
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class JobsFeatureTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun jobRepository_joinsJobsRoundsAndOffersAndReschedulesAlarms() = runTest {
        val dao = mockk<JobDao>(relaxed = true)
        val scheduler = mockk<ReminderScheduler>(relaxed = true)
        every { dao.observeJobs() } returns flowOf(
            listOf(
                JobApplicationEntity(id = 1, company = "VNG", position = "Android", appliedDate = "2026-12-10", status = "OFFERED")
            )
        )
        every { dao.observeAllRounds() } returns flowOf(
            listOf(
                InterviewRoundEntity(id = 10, jobId = 1, roundName = "Tech", scheduledDate = "2026-12-15", scheduledTime = "14:00", result = "PASS")
            )
        )
        every { dao.observeAllOffers() } returns flowOf(
            listOf(
                OfferEntity(jobId = 1, salary = "40M Gross", benefits = "Bonus 13th", decision = "PENDING")
            )
        )

        val repo = JobRepositoryImpl(dao, scheduler)
        val details = repo.observeJobsWithDetails().first()
        assertEquals(1, details.size)
        assertEquals("VNG", details[0].company)
        assertEquals(1, details[0].rounds.size)
        assertNotNull(details[0].offer)
        assertEquals("40M Gross", details[0].offer?.salary)

        repo.saveRound(InterviewRound(jobId = 1, roundName = "Final", scheduledDate = LocalDate.of(2026, 12, 20), scheduledTime = "10:00"))
        repo.saveOffer(JobOffer(jobId = 1, salary = "45M Gross"))
        coVerify(atLeast = 2) { scheduler.rescheduleAll() }
    }

    @Test
    fun jobViewModel_computesStatsAcrossAll8StatusesAndKeepsAllJobsUnfiltered() = runTest {
        val all = listOf(
            JobApplication(id = 1, company = "A", position = "Dev", status = JobStatus.APPLIED),
            JobApplication(id = 2, company = "B", position = "Dev", status = JobStatus.INTERVIEWING),
            JobApplication(id = 3, company = "C", position = "Dev", status = JobStatus.WAITING_RESULT),
            JobApplication(id = 4, company = "D", position = "Dev", status = JobStatus.PASSED),
            JobApplication(id = 5, company = "E", position = "Dev", status = JobStatus.OFFERED),
            JobApplication(id = 6, company = "F", position = "Dev", status = JobStatus.ACCEPTED),
            JobApplication(id = 7, company = "G", position = "Dev", status = JobStatus.FAILED),
            JobApplication(id = 8, company = "H", position = "Dev", status = JobStatus.DECLINED)
        )
        val repo = mockk<JobRepository>(relaxed = true)
        every { repo.observeJobsWithDetails() } returns MutableStateFlow(all)

        val vm = JobViewModel(repo)
        val j1 = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        val j2 = launch(UnconfinedTestDispatcher(testScheduler)) { vm.allJobs.collect() }
        advanceUntilIdle()

        val st = vm.uiState.value.stats
        assertEquals(8, st.total)
        assertEquals(3, st.active)          // APPLIED + INTERVIEWING + WAITING_RESULT
        assertEquals(3, st.passedOrOffer)   // PASSED + OFFERED + ACCEPTED
        assertEquals(2, st.failed)          // FAILED + DECLINED

        vm.setFilter(JobStatus.OFFERED)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.jobs.size)
        assertEquals("E", vm.uiState.value.jobs.first().company)
        // Unfiltered allJobs stays intact so JobDetailSheet never breaks when filter is active
        assertEquals(8, vm.allJobs.value.size)

        j1.cancel()
        j2.cancel()
    }
}
