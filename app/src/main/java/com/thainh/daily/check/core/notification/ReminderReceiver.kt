package com.thainh.daily.check.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: NotificationHelper.CHANNEL_CALENDAR
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 1)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Daily Check"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""
        NotificationHelper.createChannels(context)
        NotificationHelper.showNotification(context, channelId, notifId, title, body)
        RescheduleWorker.enqueueNow(context)
    }
}
