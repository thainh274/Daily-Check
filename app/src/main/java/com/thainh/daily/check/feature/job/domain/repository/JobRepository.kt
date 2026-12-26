package com.thainh.daily.check.feature.job.domain.repository

import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobOffer
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface JobRepository {
    fun observeJobsWithDetails(): Flow<List<JobApplication>>
    fun observeRoundsByDate(date: LocalDate): Flow<List<Pair<String, InterviewRound>>>
    suspend fun saveJob(job: JobApplication): Long
    suspend fun deleteJob(id: Long)
    suspend fun saveRound(round: InterviewRound): Long
    suspend fun deleteRound(id: Long)
    suspend fun saveOffer(offer: JobOffer)
    suspend fun deleteOffer(jobId: Long)
}
