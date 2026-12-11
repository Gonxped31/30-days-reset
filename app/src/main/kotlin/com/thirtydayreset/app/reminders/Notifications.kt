package com.thirtydayreset.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.thirtydayreset.app.MainActivity
import com.thirtydayreset.app.R

/** Channels and the few notifications the app posts. Never contains letter text (screens.md section 11). */
object Notifications {
    const val CHANNEL_CHECK_IN = "check_in_reminder"
    const val CHANNEL_EMERGENCY = "emergency_ready"
    private const val ID_CHECK_IN = 1001
    private const val ID_EMERGENCY = 1002

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CHECK_IN,
                context.getString(R.string.channel_check_in_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EMERGENCY,
                context.getString(R.string.channel_emergency_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    fun postCheckInReminder(context: Context) =
        post(context, CHANNEL_CHECK_IN, ID_CHECK_IN, R.string.notif_check_in_title, context.getString(R.string.notif_check_in_text))

    fun postEmergencyReady(
        context: Context,
        durationMinutes: Int,
    ) = post(
        context,
        CHANNEL_EMERGENCY,
        ID_EMERGENCY,
        R.string.notif_emergency_title,
        context.getString(R.string.notif_emergency_text, durationMinutes),
    )

    private fun post(
        context: Context,
        channel: String,
        id: Int,
        titleRes: Int,
        text: String,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val open =
            PendingIntent.getActivity(
                context,
                id,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationCompat
                .Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(titleRes))
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        @Suppress("MissingPermission") // areNotificationsEnabled() above covers POST_NOTIFICATIONS.
        manager.notify(id, notification)
    }
}
