package com.thainh.daily.check.feature.job.domain.model

import java.time.LocalDate

enum class JobStatus(val key: String) {
    APPLIED("APPLIED"),
    INTERVIEWING("INTERVIEWING"),
    WAITING_RESULT("WAITING_RESULT"),
    PASSED("PASSED"),
    FAILED("FAILED"),
    OFFERED("OFFERED"),
    ACCEPTED("ACCEPTED"),
    DECLINED("DECLINED");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: APPLIED
    }
}

enum class InterviewMode(val key: String) {
    ONLINE("ONLINE"),
    OFFLINE("OFFLINE");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: ONLINE
    }
}

enum class InterviewResult(val key: String) {
    PENDING("PENDING"),
    PASS("PASS"),
    FAIL("FAIL");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: PENDING
    }
}

enum class OfferDecision(val key: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    DECLINED("DECLINED");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: PENDING
    }
}

data class JobApplication(
    val id: Long = 0,
    val company: String,
    val position: String,
    val source: String = "",
    val expectedSalary: String = "",
    val appliedDate: LocalDate = LocalDate.now(),
    val status: JobStatus = JobStatus.APPLIED,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val rounds: List<InterviewRound> = emptyList(),
    val offer: JobOffer? = null
)

data class InterviewRound(
    val id: Long = 0,
    val jobId: Long,
    val roundName: String,
    val scheduledDate: LocalDate,
    val scheduledTime: String,
    val mode: InterviewMode = InterviewMode.ONLINE,
    val locationOrLink: String = "",
    val interviewer: String = "",
    val expectedResultDate: LocalDate? = null,
    val result: InterviewResult = InterviewResult.PENDING,
    val note: String = ""
)

data class JobOffer(
    val jobId: Long,
    val salary: String,
    val benefits: String = "",
    val startDate: LocalDate? = null,
    val responseDeadline: LocalDate? = null,
    val decision: OfferDecision = OfferDecision.PENDING,
    val note: String = ""
)

data class JobStats(
    val total: Int = 0,
    val active: Int = 0,
    val passedOrOffer: Int = 0,
    val failed: Int = 0
)
