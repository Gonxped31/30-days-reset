package com.thirtydayreset.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.thirtydayreset.app.MainActivity
import com.thirtydayreset.app.R
import java.util.Date

/** Channels and the few notifications the app posts. Never contains letter text (screens.md section 11). */
object Notifications {
    const val CHANNEL_CHECK_IN = "check_in_reminder"
    const val CHANNEL_EMERGENCY = "emergency_ready"
    const val CHANNEL_UNLOCKED = "unlocked"
    const val CHANNEL_RELOCK = "relock_heads_up"
    const val CHANNEL_KIND_WORDS = "kind_words"
    const val CHANNEL_DAY30 = "day30"
    private const val ID_KIND_WORD_BASE = 2000
    private const val ID_CHECK_IN = 1001
    private const val ID_EMERGENCY = 1002
    private const val ID_UNLOCKED = 1003
    private const val ID_RELOCK = 1004
    private const val ID_DAY30 = 1005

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
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UNLOCKED,
                context.getString(R.string.channel_unlocked_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RELOCK,
                context.getString(R.string.channel_relock_name),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_KIND_WORDS,
                context.getString(R.string.channel_kind_words_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DAY30, context.getString(R.string.channel_day30_name), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    /**
     * Ongoing "Unlocked until {time}" with a live countdown and a "Lock now" action. The system removes
     * it by itself when the window ends, even if the app is not running.
     */
    fun postUnlocked(
        context: Context,
        untilMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val lockNow =
            PendingIntent.getBroadcast(
                context,
                ID_UNLOCKED,
                Intent(context, LockNowReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_UNLOCKED)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notif_unlocked_title, clock(context, untilMs)))
                .setContentIntent(openApp(context, ID_UNLOCKED))
                .addAction(0, context.getString(R.string.notif_unlocked_lock_now), lockNow)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(untilMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setTimeoutAfter((untilMs - nowMs).coerceAtLeast(1))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
        @Suppress("MissingPermission") // areNotificationsEnabled() above covers POST_NOTIFICATIONS.
        manager.notify(ID_UNLOCKED, notification)
    }

    fun cancelUnlocked(context: Context) = NotificationManagerCompat.from(context).cancel(ID_UNLOCKED)

    /** "One minute left" / "Your apps lock at {time}." One minute before the window ends. */
    fun postRelockHeadsUp(
        context: Context,
        untilMs: Long,
    ) {
        // The time already ends in a period in some locales ("9:58 p.m."), and the sentence adds its own.
        val text = context.getString(R.string.notif_relock_text, clock(context, untilMs).removeSuffix("."))
        post(context, CHANNEL_RELOCK, ID_RELOCK, R.string.notif_relock_title, text, timeoutAfterMs = untilMs - System.currentTimeMillis())
    }

    fun cancelRelockHeadsUp(context: Context) = NotificationManagerCompat.from(context).cancel(ID_RELOCK)

    private fun clock(
        context: Context,
        epochMs: Long,
    ): String = DateFormat.getTimeFormat(context).format(Date(epochMs))

    private fun openApp(
        context: Context,
        id: Int,
        target: NotificationTarget? = null,
    ): PendingIntent =
        PendingIntent.getActivity(
            context,
            // Extras do not tell PendingIntents apart, so every notification id is its own request code.
            id,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(NotificationTarget.EXTRA, target?.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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

    fun postLetterReady(context: Context) =
        post(
            context,
            CHANNEL_DAY30,
            ID_DAY30,
            R.string.notif_day30_title,
            context.getString(R.string.notif_day30_text),
            target = NotificationTarget.DAY30,
        )

    /** "{name} sent you a kind word" with the preset in quotes. [index] keeps several words from replacing each other. */
    fun postKindWord(
        context: Context,
        index: Int,
        fromName: String,
        message: String,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val id = ID_KIND_WORD_BASE + index
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_KIND_WORDS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notif_kind_word_title, fromName))
                .setContentText(context.getString(R.string.notif_kind_word_text, message))
                .setContentIntent(openApp(context, id, NotificationTarget.FRIENDS))
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
        @Suppress("MissingPermission") // areNotificationsEnabled() above covers POST_NOTIFICATIONS.
        manager.notify(id, notification)
    }

    private fun post(
        context: Context,
        channel: String,
        id: Int,
        titleRes: Int,
        text: String,
        timeoutAfterMs: Long = 0,
        target: NotificationTarget? = null,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val notification =
            NotificationCompat
                .Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(titleRes))
                .setContentText(text)
                .setContentIntent(openApp(context, id, target))
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .apply { if (timeoutAfterMs > 0) setTimeoutAfter(timeoutAfterMs) }
                .build()
        @Suppress("MissingPermission") // areNotificationsEnabled() above covers POST_NOTIFICATIONS.
        manager.notify(id, notification)
    }
}
