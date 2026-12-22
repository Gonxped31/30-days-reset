package com.thirtydayreset.app.feature.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import com.thirtydayreset.app.billing.SubscriptionConfig
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EndRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The clock reads the 24-hour wait needs. Injected so tests are deterministic. */
interface SettingsClock {
    fun nowMs(): Long

    /** Monotonic clock, `SystemClock.elapsedRealtime()`. */
    fun elapsedMs(): Long

    /** `Settings.Global.BOOT_COUNT`. */
    fun bootCount(): Int
}

internal class AndroidSettingsClock(
    context: Context,
) : SettingsClock {
    private val resolver = context.applicationContext.contentResolver

    override fun nowMs(): Long = System.currentTimeMillis()

    override fun elapsedMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0)
}

/** Emits now and then every [periodMs], so countdowns stay fresh while a screen is collected. */
internal fun periodicTicker(periodMs: Long = 30_000L): Flow<Unit> =
    flow {
        while (true) {
            emit(Unit)
            delay(periodMs)
        }
    }

/** Whole hours and minutes left in a 24-hour wait. Minutes round up so the screen never shows 0 early. */
internal data class WaitRemaining(
    val hours: Int,
    val minutes: Int,
) {
    companion object {
        fun ofMs(remainingMs: Long): WaitRemaining {
            val totalMinutes = ((remainingMs.coerceAtLeast(0) + 59_999L) / 60_000L).toInt()
            return WaitRemaining(totalMinutes / 60, totalMinutes % 60)
        }
    }
}

internal fun EndRequest.toCoolingOff(): CoolingOff.Request =
    CoolingOff.Request(requestedAtMs, requestedElapsedRealtimeMs, requestedBootCount)

/** Time left on the end-of-reset wait. A finished wait reads as 0 h 0 min (the app finalises it elsewhere). */
internal fun EndRequest.remaining(clock: SettingsClock): WaitRemaining =
    when (val state = CoolingOff.state(toCoolingOff(), clock.nowMs(), clock.elapsedMs(), clock.bootCount())) {
        CoolingOff.State.Ready -> WaitRemaining(0, 0)
        is CoolingOff.State.Waiting -> WaitRemaining.ofMs(state.remainingMs)
    }

/** Formats a time with the phone's 12/24-hour setting. */
internal fun formatTimeOfDay(
    context: Context,
    time: LocalTime,
    locale: Locale = Locale.getDefault(),
): String {
    val skeleton = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return DateTimeFormatter.ofPattern(pattern, locale).format(time)
}

internal tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * Opens the emergency-unlock flow, which lives in the block activity. The receiving side reads the
 * boolean extra [EXTRA_OPEN_EMERGENCY]. Looked up by name so this feature does not depend on it.
 */
internal fun emergencyIntent(context: Context): Intent =
    Intent(context, Class.forName("com.thirtydayreset.app.feature.block.BlockActivity"))
        .putExtra(EXTRA_OPEN_EMERGENCY, true)

internal const val EXTRA_OPEN_EMERGENCY = "open_emergency"

/** Opens [url] in the browser. Does nothing when no app can handle it. */
internal fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing to open.
    }
}

internal const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"

/** Play's page for this app's subscription. */
internal fun manageSubscriptionUrl(applicationId: String): String =
    "$PLAY_SUBSCRIPTIONS_URL?sku=${SubscriptionConfig.PRODUCT_ID}&package=$applicationId"
