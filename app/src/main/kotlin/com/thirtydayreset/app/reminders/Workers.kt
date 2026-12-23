package com.thirtydayreset.app.reminders

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.blockingRuns
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.isRunning
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private val Context.appData get() = (applicationContext as ResetApp).graph.data

private fun Context.bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)

// Kept in the reminder preferences, which "Delete my data" already removes.
private val Context.reminderPrefs get() = getSharedPreferences(SharedPrefsReminderSettings.FILE, Context.MODE_PRIVATE)
private const val KEY_DAY30_SENT = "day30_sent_for"

/** Creation time of the letter already announced, so each letter is announced once. */
internal val Context.day30SentFor: Long get() = reminderPrefs.getLong(KEY_DAY30_SENT, 0)

/** Posts "Your letter is ready" if that is still true now, or waits for the right time. */
class Day30Worker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val data = applicationContext.appData
        val letter = data.letters.get(LetterKind.DAY1) ?: return Result.success()
        val plan = data.reset.getPlan()
        val now = ZonedDateTime.now()
        val at = Day30Reminder.postAt(now, plan, letter, applicationContext.day30SentFor) ?: return Result.success()
        if (at.isAfter(now)) {
            TimerScheduler.scheduleDay30(applicationContext, at, now)
        } else {
            Notifications.postLetterReady(applicationContext)
            applicationContext.reminderPrefs
                .edit()
                .putLong(KEY_DAY30_SENT, letter.createdAt)
                .apply()
        }
        return Result.success()
    }
}

/**
 * What the daily reminder should be booked for, or null for none. The start date is part of it so
 * that a new reset books it again after the last one ran out.
 */
internal fun checkInReminder(
    time: LocalTime,
    enabled: Boolean,
    plan: ResetPlan?,
    today: LocalDate,
): Pair<LocalTime, LocalDate>? =
    if (enabled && plan?.status == ResetStatus.ACTIVE && plan.isRunning(today)) time to plan.startDate else null

/** Posts "How did today go?" if the reset is running and today has no check-in, then books tomorrow. */
class CheckInReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val time = inputData.getString(TimerScheduler.KEY_TIME)?.let(LocalTime::parse) ?: return Result.failure()
        val zone = ZoneId.systemDefault()
        val plan = applicationContext.appData.reset.getPlan()
        val today = ProgramDay.dateOf(Instant.now(), zone)
        // Not running: post nothing and book nothing. A new reset books it again.
        if (checkInReminder(time, true, plan, today) == null) return Result.success()
        if (applicationContext.appData.checkIns.get(today) == null) Notifications.postCheckInReminder(applicationContext)
        TimerScheduler.scheduleDailyReminder(applicationContext, time, ZonedDateTime.now(zone))
        return Result.success()
    }
}

/** Read when the worker runs, so switching the heads-up off also silences one already booked. */
internal suspend fun headsUpDue(
    settings: ReminderSettings,
    until: Long,
    now: Long,
): Boolean = settings.headsUp.first() && UnlockTimerLogic.shouldPostHeadsUp(until, now)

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
        val settings = (applicationContext as ResetApp).graph.reminderSettings
        if (until != null && headsUpDue(settings, until, System.currentTimeMillis())) {
            Notifications.postRelockHeadsUp(applicationContext, until)
        }
        return Result.success()
    }
}

/**
 * Tells the person the 24-hour emergency wait is over, or checks again later. Says nothing while
 * there is nothing to unlock; the request itself is kept.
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
            TimerAction.NotifyEmergencyReady -> {
                val plan = data.reset.getPlan()
                if (plan != null && blockingRuns(plan, (applicationContext as ResetApp).graph.access.value)) {
                    Notifications.postEmergencyReady(applicationContext, plan.unlockMinutes)
                }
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
