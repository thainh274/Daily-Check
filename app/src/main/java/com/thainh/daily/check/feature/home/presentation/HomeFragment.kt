package com.thainh.daily.check.feature.home.presentation

import android.content.Intent
import android.view.View
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.thainh.daily.check.R
import com.thainh.daily.check.core.common.Formatters
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.core.ui.showToast
import com.thainh.daily.check.databinding.FragmentHomeBinding
import com.thainh.daily.check.feature.life.presentation.TimelineAdapter
import com.thainh.daily.check.feature.settings.presentation.SettingsActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalTime

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private val viewModel: HomeViewModel by viewModels()
    private lateinit var timelineAdapter: TimelineAdapter

    override fun initViewBase() {
        val hour = LocalTime.now().hour
        binding.tvGreeting.text = when {
            hour < 12 -> getString(R.string.greeting_morning)
            hour < 18 -> getString(R.string.greeting_afternoon)
            else -> getString(R.string.greeting_evening)
        }

        binding.btnSettings.setOnClickBounceListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
        binding.btnQuickIn.setOnClickBounceListener {
            viewModel.quickCheckIn()
            requireContext().showToast(getString(R.string.saved_success))
        }
        binding.btnQuickOut.setOnClickBounceListener {
            viewModel.quickCheckOut()
            requireContext().showToast(getString(R.string.saved_success))
        }

        timelineAdapter = TimelineAdapter(
            onToggle = { entry -> viewModel.toggleTimelineDone(entry.id, !entry.isDone) }
        )
        binding.rcvTodayTimeline.layoutManager = LinearLayoutManager(requireContext())
        binding.rcvTodayTimeline.adapter = timelineAdapter
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
        val hour = LocalTime.now().hour
        binding.tvGreeting.text = when {
            hour < 12 -> getString(R.string.greeting_morning)
            hour < 18 -> getString(R.string.greeting_afternoon)
            else -> getString(R.string.greeting_evening)
        }
    }

    override fun observeViewModel() {
        launchWhenStarted {
            viewModel.uiState.collectLatest { st ->
                binding.tvSolarDate.text = Formatters.formatDate(st.today)
                val leap = if (st.lunarDate.isLeapMonth) getString(R.string.lunar_leap_suffix) else ""
                binding.tvLunarDate.text = getString(
                    R.string.lunar_date_label,
                    st.lunarDate.day,
                    st.lunarDate.month,
                    leap,
                    st.canChiYear
                )

                val hol = st.nextHoliday
                if (hol != null) {
                    binding.tvHolidayBanner.visibility = View.VISIBLE
                    binding.tvHolidayBanner.text = if (hol.second == 0L) {
                        getString(R.string.today_is_holiday, hol.first.name)
                    } else {
                        getString(R.string.upcoming_holiday, hol.first.name, hol.second)
                    }
                } else {
                    binding.tvHolidayBanner.visibility = View.GONE
                }

                binding.tvCheckInStatus.text = st.todayAttendance?.checkIn?.let {
                    getString(R.string.checked_in_at, it)
                } ?: getString(R.string.not_checked)
                binding.tvCheckOutStatus.text = st.todayAttendance?.checkOut?.let {
                    getString(R.string.checked_out_at, it)
                } ?: getString(R.string.not_checked)

                binding.tvTodaySpend.text = Formatters.formatCompactVnd(st.todaySpend)
                binding.tvTasksCount.text = "${st.tasksDone}/${st.tasksTotal}"
                binding.tvInterviewsCount.text = st.activeInterviews.toString()

                timelineAdapter.submitList(st.todayTimeline)
                binding.tvEmptyTimeline.visibility = if (st.todayTimeline.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        binding.rcvTodayTimeline.adapter = null
        super.onDestroyView()
    }
}
