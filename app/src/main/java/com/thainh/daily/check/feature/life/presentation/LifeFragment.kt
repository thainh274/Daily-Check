package com.thainh.daily.check.feature.life.presentation

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import com.thainh.daily.check.R
import com.thainh.daily.check.core.ui.BaseFragment
import com.thainh.daily.check.databinding.FragmentLifeBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LifeFragment : BaseFragment<FragmentLifeBinding>(FragmentLifeBinding::inflate) {

    private var tabMediator: TabLayoutMediator? = null

    override fun initViewBase() {
        val titles = listOf(
            getString(R.string.tab_schedule),
            getString(R.string.tab_timeline),
            getString(R.string.tab_expense)
        )
        binding.viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 3
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> ScheduleFragment()
                1 -> TimelineFragment()
                else -> ExpenseFragment()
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
