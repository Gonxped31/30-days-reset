package com.thirtydayreset.app.reminders

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Enqueues the timer workers. WorkManager keeps them across reboots; there is no exact alarm. */
object TimerScheduler {
    private const val UNIQUE_CHECK_IN = "check_in_reminder"
    private const val UNIQUE_EMERGENCY = "emergency_ready"
    private const val UNIQUE_END_RESET = "end_reset"
    private const val UNIQUE_RELOCK = "relock_heads_up"
    private const val UNIQUE_KIND_WORDS = "kind_words"
    private const val UNIQUE_DAY30 = "day30_letter"
    internal const val KEY_TIME = "reminder_time"
    private const val KIND_WORDS_HOURS = 6L

    /** Checks for kind words about every six hours, when the network is up. Keeps an existing schedule. */
    fun scheduleKindWordsCheck(context: Context) {
        val request =
            PeriodicWorkRequestBuilder<KindWordsWorker>(KIND_WORDS_HOURS, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_KIND_WORDS, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Replaces any scheduled reminder. The worker reschedules itself for the next day. */
    fun scheduleDailyReminder(
        context: Context,
        time: LocalTime,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        val delay = ReminderSchedule.delayUntilNext(now, time)
        val request =
            OneTimeWorkRequestBuilder<CheckInReminderWorker>()
                .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                .setInputData(Data.Builder().putString(KEY_TIME, time.toString()).build())
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_CHECK_IN, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelDailyReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_CHECK_IN)
    }

    /** Keeps an already scheduled check while one is pending; the worker re-evaluates the state itself. */
    fun scheduleEmergencyCheck(
        context: Context,
        delayMs: Long,
    ) {
        val request =
            OneTimeWorkRequestBuilder<EmergencyReadyWorker>()
                .setInitialDelay(
                    delayMs.coerceAtLeast(0),
                    TimeUnit.MILLISECONDS,
                ).build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_EMERGENCY, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelEmergencyCheck(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_EMERGENCY)
    }

    fun scheduleEndResetCheck(
        context: Context,
        delayMs: Long,
    ) {
        val request = OneTimeWorkRequestBuilder<EndResetWorker>().setInitialDelay(delayMs.coerceAtLeast(0), TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_END_RESET, ExistingWorkPolicy.REPLACE, request)
    }

    /** Replaces any booked heads-up: only the latest unlock window matters. */
    fun scheduleRelockHeadsUp(
        context: Context,
        delayMs: Long,
    ) {
        val request =
            OneTimeWorkRequestBuilder<RelockHeadsUpWorker>()
                .setInitialDelay(
                    delayMs.coerceAtLeast(0),
                    TimeUnit.MILLISECONDS,
                ).build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_RELOCK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelRelockHeadsUp(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_RELOCK)
    }

    /** Books the day-30 notification for [at], or drops it when null. */
    fun scheduleDay30(
        context: Context,
        at: ZonedDateTime?,
        now: ZonedDateTime,
    ) {
        val work = WorkManager.getInstance(context)
        if (at == null) {
            work.cancelUniqueWork(UNIQUE_DAY30)
            return
        }
        val delay = Duration.between(now, at).toMillis()
        val request = OneTimeWorkRequestBuilder<Day30Worker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        work.enqueueUniqueWork(UNIQUE_DAY30, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelEndResetCheck(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_END_RESET)
    }
}
