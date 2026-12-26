package com.thainh.daily.check.feature.job.data.repository

import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.database.dao.JobDao
import com.thainh.daily.check.core.database.entity.InterviewRoundEntity
import com.thainh.daily.check.core.database.entity.JobApplicationEntity
import com.thainh.daily.check.core.database.entity.OfferEntity
import com.thainh.daily.check.core.notification.ReminderScheduler
import com.thainh.daily.check.feature.job.domain.model.InterviewMode
import com.thainh.daily.check.feature.job.domain.model.InterviewResult
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobOffer
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.model.OfferDecision
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JobRepositoryImpl @Inject constructor(
    private val dao: JobDao,
    private val reminderScheduler: ReminderScheduler
) : JobRepository {

    override fun observeJobsWithDetails(): Flow<List<JobApplication>> = combine(
        dao.observeJobs(),
        dao.observeAllRounds(),
        dao.observeAllOffers()
    ) { jobs, rounds, offers ->
        val roundsByJob = rounds.groupBy { it.jobId }
        val offerByJob = offers.associateBy { it.jobId }
        jobs.map { j ->
            j.toDomain(
                rounds = roundsByJob[j.id].orEmpty().map { it.toDomain() },
                offer = offerByJob[j.id]?.toDomain()
            )
        }
    }

    override fun observeRoundsByDate(date: LocalDate): Flow<List<Pair<String, InterviewRound>>> = combine(
        dao.observeJobs(),
        dao.observeRoundsByDate(date.toString())
    ) { jobs, rounds ->
        val jobMap = jobs.associateBy { it.id }
        rounds.map { r ->
            val company = jobMap[r.jobId]?.company ?: "Job"
            company to r.toDomain()
        }
    }

    override suspend fun saveJob(job: JobApplication): Long {
        val id = dao.upsertJob(job.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
        return id
    }

    override suspend fun deleteJob(id: Long) {
        dao.deleteJobById(id)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    override suspend fun saveRound(round: InterviewRound): Long {
        val id = dao.upsertRound(round.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
        return id
    }

    override suspend fun deleteRound(id: Long) {
        dao.deleteRoundById(id)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    override suspend fun saveOffer(offer: JobOffer) {
        dao.upsertOffer(offer.toEntity())
        runCatching { reminderScheduler.rescheduleAll() }
    }

    override suspend fun deleteOffer(jobId: Long) {
        dao.deleteOfferByJobId(jobId)
        runCatching { reminderScheduler.rescheduleAll() }
    }

    private fun JobApplicationEntity.toDomain(
        rounds: List<InterviewRound>,
        offer: JobOffer?
    ) = JobApplication(
        id = id,
        company = company,
        position = position,
        source = source,
        expectedSalary = expectedSalary,
        appliedDate = Formatters.parseDateOrNull(appliedDate) ?: LocalDate.now(),
        status = JobStatus.fromKey(status),
        note = note,
        updatedAt = updatedAt,
        rounds = rounds,
        offer = offer
    )

    private fun JobApplication.toEntity() = JobApplicationEntity(
        id = id,
        company = company,
        position = position,
        source = source,
        expectedSalary = expectedSalary,
        appliedDate = appliedDate.toString(),
        status = status.key,
        note = note,
        updatedAt = System.currentTimeMillis()
    )

    private fun InterviewRoundEntity.toDomain() = InterviewRound(
        id = id,
        jobId = jobId,
        roundName = roundName,
        scheduledDate = Formatters.parseDateOrNull(scheduledDate) ?: LocalDate.now(),
        scheduledTime = scheduledTime,
        mode = InterviewMode.fromKey(mode),
        locationOrLink = locationOrLink,
        interviewer = interviewer,
        expectedResultDate = Formatters.parseDateOrNull(expectedResultDate),
        result = InterviewResult.fromKey(result),
        note = note
    )

    private fun InterviewRound.toEntity() = InterviewRoundEntity(
        id = id,
        jobId = jobId,
        roundName = roundName,
        scheduledDate = scheduledDate.toString(),
        scheduledTime = scheduledTime,
        mode = mode.key,
        locationOrLink = locationOrLink,
        interviewer = interviewer,
        expectedResultDate = expectedResultDate?.toString(),
        result = result.key,
        note = note
    )

    private fun OfferEntity.toDomain() = JobOffer(
        jobId = jobId,
        salary = salary,
        benefits = benefits,
        startDate = Formatters.parseDateOrNull(startDate),
        responseDeadline = Formatters.parseDateOrNull(responseDeadline),
        decision = OfferDecision.fromKey(decision),
        note = note
    )

    private fun JobOffer.toEntity() = OfferEntity(
        jobId = jobId,
        salary = salary,
        benefits = benefits,
        startDate = startDate?.toString(),
        responseDeadline = responseDeadline?.toString(),
        decision = decision.key,
        note = note
    )
}
