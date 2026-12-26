package com.thainh.daily.check.feature.job.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobOffer
import com.thainh.daily.check.feature.job.domain.model.JobStats
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JobsUiState(
    val jobs: List<JobApplication> = emptyList(),
    val stats: JobStats = JobStats(),
    val selectedFilter: JobStatus? = null
)

@HiltViewModel
class JobViewModel @Inject constructor(
    private val repository: JobRepository
) : ViewModel() {

    private val _filter = MutableStateFlow<JobStatus?>(null)

    val allJobs: StateFlow<List<JobApplication>> = repository.observeJobsWithDetails()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<JobsUiState> = combine(
        allJobs,
        _filter
    ) { all, filter ->
        val stats = JobStats(
            total = all.size,
            active = all.count {
                it.status == JobStatus.APPLIED ||
                    it.status == JobStatus.INTERVIEWING ||
                    it.status == JobStatus.WAITING_RESULT
            },
            passedOrOffer = all.count {
                it.status == JobStatus.PASSED ||
                    it.status == JobStatus.OFFERED ||
                    it.status == JobStatus.ACCEPTED
            },
            failed = all.count { it.status == JobStatus.FAILED || it.status == JobStatus.DECLINED }
        )
        val visible = if (filter == null) all else all.filter { it.status == filter }
        JobsUiState(jobs = visible, stats = stats, selectedFilter = filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JobsUiState())

    fun setFilter(status: JobStatus?) {
        _filter.value = status
    }

    fun saveJob(job: JobApplication) {
        viewModelScope.launch { repository.saveJob(job) }
    }

    fun deleteJob(id: Long) {
        viewModelScope.launch { repository.deleteJob(id) }
    }

    fun saveRound(round: InterviewRound) {
        viewModelScope.launch { repository.saveRound(round) }
    }

    fun deleteRound(id: Long) {
        viewModelScope.launch { repository.deleteRound(id) }
    }

    fun saveOffer(offer: JobOffer) {
        viewModelScope.launch { repository.saveOffer(offer) }
    }
}
