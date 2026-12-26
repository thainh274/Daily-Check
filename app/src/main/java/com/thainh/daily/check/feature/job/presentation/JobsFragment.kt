package com.thainh.daily.check.feature.job.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.ui.BaseBottomSheet
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.FragmentJobsBinding
import com.thainh.daily.check.databinding.ItemInterviewRoundBinding
import com.thainh.daily.check.databinding.ItemJobBinding
import com.thainh.daily.check.databinding.SheetAddJobBinding
import com.thainh.daily.check.databinding.SheetAddRoundBinding
import com.thainh.daily.check.databinding.SheetEditOfferBinding
import com.thainh.daily.check.databinding.SheetJobDetailBinding
import com.thainh.daily.check.feature.job.domain.model.InterviewMode
import com.thainh.daily.check.feature.job.domain.model.InterviewResult
import com.thainh.daily.check.feature.job.domain.model.InterviewRound
import com.thainh.daily.check.feature.job.domain.model.JobApplication
import com.thainh.daily.check.feature.job.domain.model.JobOffer
import com.thainh.daily.check.feature.job.domain.model.JobStatus
import com.thainh.daily.check.feature.job.domain.model.OfferDecision
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.util.Locale

@AndroidEntryPoint
class JobsFragment : BaseFragment<FragmentJobsBinding>(FragmentJobsBinding::inflate) {

    private val viewModel: JobViewModel by viewModels()
    private lateinit var adapter: JobAdapter

    override fun initViewBase() {
        adapter = JobAdapter(
            onClick = { job ->
                JobDetailSheet(
                    jobId = job.id,
                    viewModel = viewModel,
                    onEditJob = { current ->
                        AddJobSheet(current) { updated ->
                            viewModel.saveJob(updated)
                            requireContext().showToast(getString(R.string.saved_success))
                        }.showSafely(childFragmentManager, "edit_job")
                    }
                ).showSafely(childFragmentManager, "job_detail")
            },
            onDelete = { job ->
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.confirm_delete)
                    .setPositiveButton(R.string.delete) { _, _ -> viewModel.deleteJob(job.id) }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.rcvJobs.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvJobs.adapter = adapter

        binding.chipAll.setOnClickListener { viewModel.setFilter(null) }
        binding.chipInterview.setOnClickListener { viewModel.setFilter(JobStatus.INTERVIEWING) }
        binding.chipWaiting.setOnClickListener { viewModel.setFilter(JobStatus.WAITING_RESULT) }
        binding.chipPassed.setOnClickListener { viewModel.setFilter(JobStatus.PASSED) }
        binding.chipOffer.setOnClickListener { viewModel.setFilter(JobStatus.OFFERED) }
        binding.chipFailed.setOnClickListener { viewModel.setFilter(JobStatus.FAILED) }

        binding.fabAdd.setOnClickBounceListener {
            AddJobSheet(null) { job ->
                viewModel.saveJob(job)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_job")
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.uiState.collectLatest { state ->
                val st = state.stats
                binding.tvStats.text = getString(
                    R.string.job_stats_format,
                    st.total,
                    st.active,
                    st.passedOrOffer,
                    st.failed
                )
                adapter.submitList(state.jobs)
                binding.tvEmpty.visibility = if (state.jobs.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvJobs.adapter = null
        super.onDestroyView()
    }
}

private class JobAdapter(
    private val onClick: (JobApplication) -> Unit,
    private val onDelete: (JobApplication) -> Unit
) : ListAdapter<JobApplication, JobAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemJobBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemJobBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvCompany.text = item.company
            tvPosition.text = item.position
            val (label, colorRes) = jobStatusDisplay(ctx, item.status)
            tvStatus.text = label
            tvStatus.setTextColor(ContextCompat.getColor(ctx, colorRes))
            vAccent.backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(ctx, colorRes)
            )

            val latestRound = item.rounds.lastOrNull()
            val roundSummary = if (latestRound != null) {
                val resDate = latestRound.expectedResultDate?.let { " · KQ: ${Formatters.formatDate(it)}" }.orEmpty()
                "${latestRound.roundName}: ${Formatters.formatDate(latestRound.scheduledDate)} ${latestRound.scheduledTime}$resDate"
            } else {
                "Ngày nộp: ${Formatters.formatDate(item.appliedDate)}"
            }
            val offerStr = item.offer?.let { " · Offer: ${it.salary}" }.orEmpty()
            tvRoundSummary.text = "$roundSummary$offerStr"

            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<JobApplication>() {
            override fun areItemsTheSame(a: JobApplication, b: JobApplication) = a.id == b.id
            override fun areContentsTheSame(a: JobApplication, b: JobApplication) = a == b
        }
    }
}

fun jobStatusDisplay(ctx: android.content.Context, status: JobStatus): Pair<String, Int> = when (status) {
    JobStatus.APPLIED -> ctx.getString(R.string.job_applied) to R.color.status_info
    JobStatus.INTERVIEWING -> ctx.getString(R.string.job_interviewing) to R.color.accent_job
    JobStatus.WAITING_RESULT -> ctx.getString(R.string.job_waiting) to R.color.status_purple
    JobStatus.PASSED -> ctx.getString(R.string.job_passed) to R.color.status_success
    JobStatus.FAILED -> ctx.getString(R.string.job_failed) to R.color.status_danger
    JobStatus.OFFERED -> ctx.getString(R.string.job_offered) to R.color.status_success
    JobStatus.ACCEPTED -> ctx.getString(R.string.job_accepted) to R.color.status_success
    JobStatus.DECLINED -> ctx.getString(R.string.job_declined) to R.color.text_muted
}

class JobDetailSheet(
    private val jobId: Long = -1L,
    private val viewModel: JobViewModel? = null,
    private val onEditJob: (JobApplication) -> Unit = {}
) : BaseBottomSheet<SheetJobDetailBinding>(SheetJobDetailBinding::inflate) {

    private var currentJob: JobApplication? = null

    override fun initViewBase() {
        val vm = viewModel ?: return
        val roundAdapter = RoundAdapter(
            onClick = { round ->
                AddRoundSheet(jobId, round) { updated ->
                    vm.saveRound(updated)
                }.show(childFragmentManager, "edit_round")
            },
            onDelete = { round -> vm.deleteRound(round.id) }
        )
        binding.rcvRounds.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvRounds.adapter = roundAdapter

        binding.btnEditJob.setOnClickListener {
            currentJob?.let {
                dismiss()
                onEditJob(it)
            }
        }
        binding.btnAddRound.setOnClickListener {
            AddRoundSheet(jobId, null) { round ->
                vm.saveRound(round)
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "add_round")
        }
        binding.btnEditOffer.setOnClickListener {
            EditOfferSheet(jobId, currentJob?.offer) { offer ->
                vm.saveOffer(offer)
                currentJob?.let { job ->
                    val nextStatus = when (offer.decision) {
                        OfferDecision.ACCEPTED -> JobStatus.ACCEPTED
                        OfferDecision.DECLINED -> JobStatus.DECLINED
                        OfferDecision.PENDING -> if (job.status != JobStatus.OFFERED) JobStatus.OFFERED else job.status
                    }
                    if (nextStatus != job.status) {
                        vm.saveJob(job.copy(status = nextStatus))
                    }
                }
                requireContext().showToast(getString(R.string.saved_success))
            }.showSafely(childFragmentManager, "edit_offer")
        }

        // Observe live unfiltered job updates from parent ViewModel
        vm.allJobs.value.firstOrNull { it.id == jobId }?.let { bindJob(it, roundAdapter) }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                vm.allJobs.collectLatest { list ->
                    val job = list.firstOrNull { it.id == jobId } ?: return@collectLatest
                    bindJob(job, roundAdapter)
                }
            }
        }
    }

    private fun bindJob(job: JobApplication, roundAdapter: RoundAdapter) {
        currentJob = job
        binding.tvCompany.text = job.company
        binding.tvPosition.text = job.position
        val (statusText, colorRes) = jobStatusDisplay(requireContext(), job.status)
        binding.tvStatus.text = statusText
        binding.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
        binding.tvMeta.text = listOf(
            job.source.takeIf { it.isNotBlank() },
            job.expectedSalary.takeIf { it.isNotBlank() }?.let { "Lương: $it" },
            job.note.takeIf { it.isNotBlank() }
        ).filterNotNull().joinToString(" · ")

        roundAdapter.submitList(job.rounds)
        binding.tvEmptyRounds.visibility = if (job.rounds.isEmpty()) View.VISIBLE else View.GONE

        val offer = job.offer
        if (offer != null) {
            val deadlineStr = offer.responseDeadline?.let { "\nHạn phản hồi: ${Formatters.formatDate(it)}" }.orEmpty()
            val startStr = offer.startDate?.let { "\nNgày nhận việc: ${Formatters.formatDate(it)}" }.orEmpty()
            binding.tvOfferSummary.text = "Lương: ${offer.salary}\nPhúc lợi: ${offer.benefits.ifBlank { "-" }}$startStr$deadlineStr\nQuyết định: ${offer.decision.key}"
        } else {
            binding.tvOfferSummary.text = getString(R.string.empty_list)
        }
    }
}

private class RoundAdapter(
    private val onClick: (InterviewRound) -> Unit,
    private val onDelete: (InterviewRound) -> Unit
) : ListAdapter<InterviewRound, RoundAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemInterviewRoundBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemInterviewRoundBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvRoundName.text = item.roundName
            tvDateTime.text = "${Formatters.formatDate(item.scheduledDate)} · ${item.scheduledTime} (${item.mode.key})"
            val resultDate = item.expectedResultDate?.let { "Hẹn KQ: ${Formatters.formatDate(it)}" }.orEmpty()
            tvDetails.text = listOf(item.locationOrLink, resultDate, item.note).filter { it.isNotBlank() }.joinToString(" · ")
            tvDetails.visibility = if (tvDetails.text.isBlank()) View.GONE else View.VISIBLE

            val (resLabel, colorRes) = when (item.result) {
                InterviewResult.PASS -> ctx.getString(R.string.result_pass) to R.color.status_success
                InterviewResult.FAIL -> ctx.getString(R.string.result_fail) to R.color.status_danger
                InterviewResult.PENDING -> ctx.getString(R.string.result_pending) to R.color.status_warning
            }
            tvResult.text = resLabel
            tvResult.setTextColor(ContextCompat.getColor(ctx, colorRes))

            root.setOnClickListener { onClick(item) }
            btnDelete.setOnClickListener { onDelete(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<InterviewRound>() {
            override fun areItemsTheSame(a: InterviewRound, b: InterviewRound) = a.id == b.id
            override fun areContentsTheSame(a: InterviewRound, b: InterviewRound) = a == b
        }
    }
}

class AddJobSheet(
    private val existing: JobApplication? = null,
    private val onSave: (JobApplication) -> Unit = {}
) : BaseBottomSheet<SheetAddJobBinding>(SheetAddJobBinding::inflate) {

    override fun initViewBase() {
        binding.etCompany.setText(existing?.company.orEmpty())
        binding.etPosition.setText(existing?.position.orEmpty())
        binding.etSource.setText(existing?.source.orEmpty())
        binding.etSalary.setText(existing?.expectedSalary.orEmpty())
        binding.etNote.setText(existing?.note.orEmpty())

        when (existing?.status ?: JobStatus.INTERVIEWING) {
            JobStatus.APPLIED -> binding.chipApplied.isChecked = true
            JobStatus.INTERVIEWING -> binding.chipInterview.isChecked = true
            JobStatus.WAITING_RESULT -> binding.chipWaiting.isChecked = true
            JobStatus.PASSED -> binding.chipPassed.isChecked = true
            JobStatus.FAILED -> binding.chipFailed.isChecked = true
            JobStatus.OFFERED -> binding.chipOffer.isChecked = true
            JobStatus.ACCEPTED -> binding.chipAccepted.isChecked = true
            JobStatus.DECLINED -> binding.chipDeclined.isChecked = true
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val company = binding.etCompany.text?.toString()?.trim().orEmpty()
            val position = binding.etPosition.text?.toString()?.trim().orEmpty()
            if (company.isBlank() || position.isBlank()) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val status = when {
                binding.chipApplied.isChecked -> JobStatus.APPLIED
                binding.chipWaiting.isChecked -> JobStatus.WAITING_RESULT
                binding.chipPassed.isChecked -> JobStatus.PASSED
                binding.chipFailed.isChecked -> JobStatus.FAILED
                binding.chipOffer.isChecked -> JobStatus.OFFERED
                binding.chipAccepted.isChecked -> JobStatus.ACCEPTED
                binding.chipDeclined.isChecked -> JobStatus.DECLINED
                else -> JobStatus.INTERVIEWING
            }
            onSave(
                JobApplication(
                    id = existing?.id ?: 0,
                    company = company,
                    position = position,
                    source = binding.etSource.text?.toString()?.trim().orEmpty(),
                    expectedSalary = binding.etSalary.text?.toString()?.trim().orEmpty(),
                    appliedDate = existing?.appliedDate ?: LocalDate.now(),
                    status = status,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}

class AddRoundSheet(
    private val jobId: Long = -1L,
    private val existing: InterviewRound? = null,
    private val onSave: (InterviewRound) -> Unit = {}
) : BaseBottomSheet<SheetAddRoundBinding>(SheetAddRoundBinding::inflate) {

    private var schedDate: LocalDate = existing?.scheduledDate ?: LocalDate.now()
    private var schedTime: String = existing?.scheduledTime ?: "14:00"
    private var expectedResultDate: LocalDate? = existing?.expectedResultDate ?: schedDate.plusDays(3)

    override fun initViewBase() {
        binding.etRoundName.setText(existing?.roundName.orEmpty())
        binding.etLocation.setText(existing?.locationOrLink.orEmpty())
        binding.etNote.setText(existing?.note.orEmpty())
        binding.tvSchedDate.text = Formatters.formatDate(schedDate)
        binding.tvSchedTime.text = schedTime
        binding.tvResultDate.text = expectedResultDate?.let(Formatters::formatDate) ?: "--/--/----"

        if (existing?.mode == InterviewMode.OFFLINE) binding.rbOffline.isChecked = true else binding.rbOnline.isChecked = true
        when (existing?.result ?: InterviewResult.PENDING) {
            InterviewResult.PENDING -> binding.rbPending.isChecked = true
            InterviewResult.PASS -> binding.rbPass.isChecked = true
            InterviewResult.FAIL -> binding.rbFail.isChecked = true
        }

        binding.tvSchedDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                schedDate = LocalDate.of(y, m + 1, d)
                binding.tvSchedDate.text = Formatters.formatDate(schedDate)
            }, schedDate.year, schedDate.monthValue - 1, schedDate.dayOfMonth).show()
        }
        binding.tvSchedTime.setOnClickListener {
            val t = Formatters.parseTimeOrNull(schedTime)
            TimePickerDialog(requireContext(), { _, h, m ->
                schedTime = String.format(Locale.US, "%02d:%02d", h, m)
                binding.tvSchedTime.text = schedTime
            }, t?.hour ?: 14, t?.minute ?: 0, true).show()
        }
        binding.tvResultDate.setOnClickListener {
            val base = expectedResultDate ?: schedDate.plusDays(3)
            DatePickerDialog(requireContext(), { _, y, m, d ->
                expectedResultDate = LocalDate.of(y, m + 1, d)
                binding.tvResultDate.text = Formatters.formatDate(expectedResultDate!!)
            }, base.year, base.monthValue - 1, base.dayOfMonth).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val name = binding.etRoundName.text?.toString()?.trim().orEmpty()
            if (name.isBlank()) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val result = when {
                binding.rbPass.isChecked -> InterviewResult.PASS
                binding.rbFail.isChecked -> InterviewResult.FAIL
                else -> InterviewResult.PENDING
            }
            onSave(
                InterviewRound(
                    id = existing?.id ?: 0,
                    jobId = jobId,
                    roundName = name,
                    scheduledDate = schedDate,
                    scheduledTime = schedTime,
                    mode = if (binding.rbOffline.isChecked) InterviewMode.OFFLINE else InterviewMode.ONLINE,
                    locationOrLink = binding.etLocation.text?.toString()?.trim().orEmpty(),
                    expectedResultDate = expectedResultDate,
                    result = result,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}

class EditOfferSheet(
    private val jobId: Long = -1L,
    private val existing: JobOffer? = null,
    private val onSave: (JobOffer) -> Unit = {}
) : BaseBottomSheet<SheetEditOfferBinding>(SheetEditOfferBinding::inflate) {

    private var deadline: LocalDate = existing?.responseDeadline ?: LocalDate.now().plusDays(7)
    private var startDate: LocalDate = existing?.startDate ?: LocalDate.now().plusDays(30)

    override fun initViewBase() {
        binding.etSalary.setText(existing?.salary.orEmpty())
        binding.etBenefits.setText(existing?.benefits.orEmpty())
        binding.etNote.setText(existing?.note.orEmpty())
        binding.tvDeadline.text = Formatters.formatDate(deadline)
        binding.tvStartDate.text = Formatters.formatDate(startDate)

        when (existing?.decision ?: OfferDecision.PENDING) {
            OfferDecision.PENDING -> binding.rbPending.isChecked = true
            OfferDecision.ACCEPTED -> binding.rbAccepted.isChecked = true
            OfferDecision.DECLINED -> binding.rbDeclined.isChecked = true
        }

        binding.tvDeadline.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                deadline = LocalDate.of(y, m + 1, d)
                binding.tvDeadline.text = Formatters.formatDate(deadline)
            }, deadline.year, deadline.monthValue - 1, deadline.dayOfMonth).show()
        }
        binding.tvStartDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                startDate = LocalDate.of(y, m + 1, d)
                binding.tvStartDate.text = Formatters.formatDate(startDate)
            }, startDate.year, startDate.monthValue - 1, startDate.dayOfMonth).show()
        }

        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnSave.setOnClickListener {
            val salary = binding.etSalary.text?.toString()?.trim().orEmpty()
            if (salary.isBlank()) {
                requireContext().showToast(getString(R.string.required_field))
                return@setOnClickListener
            }
            val decision = when {
                binding.rbAccepted.isChecked -> OfferDecision.ACCEPTED
                binding.rbDeclined.isChecked -> OfferDecision.DECLINED
                else -> OfferDecision.PENDING
            }
            onSave(
                JobOffer(
                    jobId = jobId,
                    salary = salary,
                    benefits = binding.etBenefits.text?.toString()?.trim().orEmpty(),
                    startDate = startDate,
                    responseDeadline = deadline,
                    decision = decision,
                    note = binding.etNote.text?.toString()?.trim().orEmpty()
                )
            )
            dismiss()
        }
    }
}
