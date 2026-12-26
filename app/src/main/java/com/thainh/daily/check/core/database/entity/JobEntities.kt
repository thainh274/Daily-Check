package com.thainh.daily.check.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "job_applications")
data class JobApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val company: String,
    val position: String,
    val source: String = "",
    val expectedSalary: String = "",
    val appliedDate: String, // yyyy-MM-dd
    val status: String = "APPLIED", // APPLIED, INTERVIEWING, WAITING_RESULT, PASSED, FAILED, OFFERED, ACCEPTED, DECLINED
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "interview_rounds",
    foreignKeys = [
        ForeignKey(
            entity = JobApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["jobId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("jobId")]
)
data class InterviewRoundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobId: Long,
    val roundName: String,
    val scheduledDate: String, // yyyy-MM-dd
    val scheduledTime: String, // HH:mm
    val mode: String = "ONLINE", // ONLINE, OFFLINE
    val locationOrLink: String = "",
    val interviewer: String = "",
    val expectedResultDate: String? = null, // yyyy-MM-dd
    val result: String = "PENDING", // PENDING, PASS, FAIL
    val note: String = ""
)

@Entity(
    tableName = "job_offers",
    foreignKeys = [
        ForeignKey(
            entity = JobApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["jobId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class OfferEntity(
    @PrimaryKey val jobId: Long,
    val salary: String,
    val benefits: String = "",
    val startDate: String? = null,
    val responseDeadline: String? = null,
    val decision: String = "PENDING", // PENDING, ACCEPTED, DECLINED
    val note: String = ""
)
