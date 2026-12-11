package com.thirtydayreset.app.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Enqueues the timer workers. WorkManager keeps them across reboots; there is no exact alarm. */
object TimerScheduler {
    private const val UNIQUE_CHECK_IN = "check_in_reminder"
    private const val UNIQUE_EMERGENCY = "emergency_ready"
    private const val UNIQUE_END_RESET = "end_reset"
    internal const val KEY_TIME = "reminder_time"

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

    fun cancelEndResetCheck(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_END_RESET)
    }
}
