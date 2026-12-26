package com.thainh.daily.check.feature.main.presentation

import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.thainh.daily.check.R
import com.thainh.daily.check.core.ui.BaseActivity
import com.thainh.daily.check.databinding.ActivityMainBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : BaseActivity<ActivityMainBinding>(ActivityMainBinding::inflate) {

    override fun initViewBase() {
        val navHost = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        val navController = navHost.navController
        binding.bottomNav.setupWithNavController(navController)
    }

    override fun callBackPress() {
        val navHost = supportFragmentManager.findFragmentById(R.id.navHostFragment) as? NavHostFragment
        val navController = navHost?.navController
        if (navController != null && navController.currentDestination?.id != R.id.homeFragment) {
            navController.navigate(R.id.homeFragment)
        } else {
            finish()
        }
    }
}
