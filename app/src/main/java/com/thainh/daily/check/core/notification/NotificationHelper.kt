package com.thainh.daily.check.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.thainh.daily.check.R
import com.thainh.daily.check.feature.main.presentation.MainActivity

object NotificationHelper {

    const val CHANNEL_CALENDAR = "daily_check_calendar"
    const val CHANNEL_ATTENDANCE = "daily_check_attendance"
    const val CHANNEL_TASK = "daily_check_task"
    const val CHANNEL_INTERVIEW = "daily_check_interview"
    const val CHANNEL_BUDGET = "daily_check_budget"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_CALENDAR, context.getString(R.string.notif_channel_calendar), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_ATTENDANCE, context.getString(R.string.notif_channel_attendance), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_TASK, context.getString(R.string.notif_channel_task), NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_INTERVIEW, context.getString(R.string.notif_channel_interview), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_BUDGET, context.getString(R.string.notif_channel_budget), NotificationManager.IMPORTANCE_DEFAULT)
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_nav_calendar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
