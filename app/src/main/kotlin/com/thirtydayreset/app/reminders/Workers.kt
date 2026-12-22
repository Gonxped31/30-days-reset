package com.thirtydayreset.app.reminders

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetStatus
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val Context.appData get() = (applicationContext as ResetApp).graph.data

private fun Context.bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)

/** Posts "How did today go?" if the reset is active and today has no check-in, then books tomorrow. */
class CheckInReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val time = inputData.getString(TimerScheduler.KEY_TIME)?.let(LocalTime::parse) ?: return Result.failure()
        val zone = ZoneId.systemDefault()
        val plan = applicationContext.appData.reset.getPlan()
        val today = ProgramDay.dateOf(Instant.now(), zone)
        if (plan?.status == ResetStatus.ACTIVE && applicationContext.appData.checkIns.get(today) == null) {
            Notifications.postCheckInReminder(applicationContext)
        }
        // Keep the reminder going while a reset is running; a new reset schedules it again.
        if (plan?.status == ResetStatus.ACTIVE) TimerScheduler.scheduleDailyReminder(applicationContext, time, ZonedDateTime.now(zone))
        return Result.success()
    }
}

/** One minute before an unlock window ends, says when the apps lock again. */
class RelockHeadsUpWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val until =
            applicationContext.appData.unlocks
                .observeUnlockedUntil()
                .first()
        if (until != null && UnlockTimerLogic.shouldPostHeadsUp(until, System.currentTimeMillis())) {
            Notifications.postRelockHeadsUp(applicationContext, until)
        }
        return Result.success()
    }
}

/**
 * Tells the person the 24-hour emergency wait is over, or checks again later. Says nothing in
 * letters-only mode, where there is nothing to unlock; the request itself is kept.
 */
class EmergencyReadyWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val data = applicationContext.appData
        val request = data.unlocks.observeEmergency().first()
        when (
            val action =
                TimerLogic.emergency(request, System.currentTimeMillis(), SystemClock.elapsedRealtime(), applicationContext.bootCount())
        ) {
            TimerAction.NotifyEmergencyReady ->
                if ((applicationContext as ResetApp).graph.access.value) {
                    Notifications.postEmergencyReady(applicationContext, data.reset.getPlan()?.unlockMinutes ?: 15)
                }
            is TimerAction.RunAgainIn -> TimerScheduler.scheduleEmergencyCheck(applicationContext, action.delayMs)
            else -> Unit
        }
        return Result.success()
    }
}

/** When the end-my-reset wait is over, ends the reset so blocking stops for good. */
class EndResetWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val data = applicationContext.appData
        val request = data.reset.observeEndRequest().first()
        when (
            val action =
                TimerLogic.endReset(request, System.currentTimeMillis(), SystemClock.elapsedRealtime(), applicationContext.bootCount())
        ) {
            TimerAction.EndReset -> data.reset.markEnded(System.currentTimeMillis())
            is TimerAction.RunAgainIn -> TimerScheduler.scheduleEndResetCheck(applicationContext, action.delayMs)
            else -> Unit
        }
        return Result.success()
    }
}

/** Looks for kind words from friends and posts one notification for each. Skipped at night and for people without a group account. */
class KindWordsWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        KindWordNotifier.checkAndNotify(applicationContext, (applicationContext as ResetApp).graph)
        return Result.success()
    }
}
