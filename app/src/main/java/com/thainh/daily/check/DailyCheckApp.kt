package com.thainh.daily.check

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.thainh.daily.check.core.locale.LanguageManager
import com.thainh.daily.check.core.notification.NotificationHelper
import com.thainh.daily.check.core.notification.RescheduleWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class DailyCheckApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(LanguageManager.getSavedThemeMode(this))
        LanguageManager.applySavedLocaleOnStart(this)
        NotificationHelper.createChannels(this)
        RescheduleWorker.enqueuePeriodic(this)
    }
}
