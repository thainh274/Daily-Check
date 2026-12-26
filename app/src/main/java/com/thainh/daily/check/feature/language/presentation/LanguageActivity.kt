package com.thainh.daily.check.feature.language.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.locale.AppLanguage
import com.thainh.daily.check.core.locale.LanguageManager
import com.thainh.daily.check.core.ui.BaseActivity
import com.thainh.daily.check.core.ui.setOnClickBounceListener
import com.thainh.daily.check.databinding.ActivityLanguageBinding
import com.thainh.daily.check.feature.main.presentation.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LanguageActivity : BaseActivity<ActivityLanguageBinding>(ActivityLanguageBinding::inflate) {

    companion object {
        const val EXTRA_FROM_SPLASH = "extra_from_splash"
        private const val REQ_POST_NOTIFICATIONS = 100
    }

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    private var selectedCode: String = AppLanguage.DEFAULT.code
    private var isFromSplash: Boolean = false
    private lateinit var adapter: LanguageAdapter

    override fun initViewBase() {
        isFromSplash = intent.getBooleanExtra(EXTRA_FROM_SPLASH, false)
        selectedCode = LanguageManager.getLanguageCode(this)

        if (isFromSplash) {
            binding.btnBack.visibility = View.GONE
            requestNotificationPermissionIfNeeded()
        } else {
            binding.btnBack.visibility = View.VISIBLE
            binding.btnBack.setOnClickBounceListener {
                finish()
            }
        }

        adapter = LanguageAdapter(
            items = AppLanguage.entries,
            selectedCode = selectedCode
        ) { lang ->
            selectedCode = lang.code
            adapter.updateSelected(selectedCode)
        }

        binding.rcvLanguage.layoutManager = LinearLayoutManager(this)
        binding.rcvLanguage.adapter = adapter

        binding.btnApply.setOnClickBounceListener {
            binding.btnApply.isEnabled = false
            lifecycleScope.launch {
                settingsDataStore.setLanguage(selectedCode, markSelected = true)
                LanguageManager.saveAndApplyLanguage(this@LanguageActivity, selectedCode, markSelected = true)
                startActivity(
                    Intent(this@LanguageActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
        }
    }

    override fun callBackPress() {
        if (isFromSplash) {
            finishAffinity()
        } else {
            finish()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQ_POST_NOTIFICATIONS
                )
            }
        }
    }
}
