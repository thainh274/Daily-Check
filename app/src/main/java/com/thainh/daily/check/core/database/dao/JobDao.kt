package com.thainh.daily.check.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.thainh.daily.check.core.database.entity.InterviewRoundEntity
import com.thainh.daily.check.core.database.entity.JobApplicationEntity
import com.thainh.daily.check.core.database.entity.OfferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface JobDao {
    @Query("SELECT * FROM job_applications ORDER BY updatedAt DESC")
    fun observeJobs(): Flow<List<JobApplicationEntity>>

    @Query("SELECT * FROM job_applications WHERE id = :id")
    fun observeJobById(id: Long): Flow<JobApplicationEntity?>

    @Query("SELECT * FROM job_applications")
    suspend fun getAllJobsOnce(): List<JobApplicationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(entity: JobApplicationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllJobs(entities: List<JobApplicationEntity>)

    @Query("DELETE FROM job_applications WHERE id = :id")
    suspend fun deleteJobById(id: Long)

    @Query("DELETE FROM job_applications")
    suspend fun clearJobs()

    // Interview Rounds
    @Query("SELECT * FROM interview_rounds WHERE jobId = :jobId ORDER BY scheduledDate ASC, scheduledTime ASC")
    fun observeRoundsForJob(jobId: Long): Flow<List<InterviewRoundEntity>>

    @Query("SELECT * FROM interview_rounds ORDER BY scheduledDate ASC, scheduledTime ASC")
    fun observeAllRounds(): Flow<List<InterviewRoundEntity>>

    @Query("SELECT * FROM interview_rounds WHERE scheduledDate = :date ORDER BY scheduledTime ASC")
    fun observeRoundsByDate(date: String): Flow<List<InterviewRoundEntity>>

    @Query("SELECT * FROM interview_rounds")
    suspend fun getAllRoundsOnce(): List<InterviewRoundEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRound(entity: InterviewRoundEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRounds(entities: List<InterviewRoundEntity>)

    @Query("DELETE FROM interview_rounds WHERE id = :id")
    suspend fun deleteRoundById(id: Long)

    @Query("DELETE FROM interview_rounds")
    suspend fun clearRounds()

    // Offers
    @Query("SELECT * FROM job_offers WHERE jobId = :jobId LIMIT 1")
    fun observeOfferForJob(jobId: Long): Flow<OfferEntity?>

    @Query("SELECT * FROM job_offers")
    fun observeAllOffers(): Flow<List<OfferEntity>>

    @Query("SELECT * FROM job_offers")
    suspend fun getAllOffersOnce(): List<OfferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOffer(entity: OfferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOffers(entities: List<OfferEntity>)

    @Query("DELETE FROM job_offers WHERE jobId = :jobId")
    suspend fun deleteOfferByJobId(jobId: Long)

    @Query("DELETE FROM job_offers")
    suspend fun clearOffers()
}
