package com.thainh.daily.check.feature.company.presentation

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import com.thainh.daily.check.R
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.databinding.FragmentCompanyBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CompanyFragment : BaseFragment<FragmentCompanyBinding>(FragmentCompanyBinding::inflate) {

    private var tabMediator: TabLayoutMediator? = null

    override fun initViewBase() {
        val titles = listOf(
            getString(R.string.tab_attendance),
            getString(R.string.tab_salary),
            getString(R.string.tab_company_events),
            getString(R.string.tab_tasks)
        )
        binding.viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 4
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> AttendanceFragment()
                1 -> SalaryFragment()
                2 -> CompanyEventsFragment()
                else -> TasksFragment()
            }
        }
        tabMediator = TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, pos ->
            tab.text = titles[pos]
        }.also { it.attach() }
    }

    override fun onDestroyView() {
        tabMediator?.detach()
        tabMediator = null
        binding.viewPager.adapter = null
        super.onDestroyView()
    }
}
