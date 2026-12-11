package com.thirtydayreset.app.feature.home

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.thirtydayreset.blocking.api.BlockingEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** The two raw device clocks that CoolingOff needs besides the wall clock. */
interface DeviceClock {
    fun elapsedRealtimeMs(): Long

    fun bootCount(): Int
}

class AndroidDeviceClock(
    context: Context,
) : DeviceClock {
    private val resolver = context.applicationContext.contentResolver

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0)
}

/** Wall clock that follows the phone's time zone even when it changes while the app runs. */
class DeviceZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}

/** Whether the blocking engine has everything it needs. Re-read on resume, never cached. */
fun interface BlockingStatus {
    fun isOn(): Boolean
}

fun BlockingEngine.asStatus(): BlockingStatus = BlockingStatus { requirements.all { isMet(it) } }

/** Emits every [periodMs] so countdowns and "Sleep well" stay current. Screens also refresh on resume. */
fun minuteTicks(periodMs: Long = 30_000L): Flow<Unit> =
    flow {
        while (true) {
            delay(periodMs)
            emit(Unit)
        }
    }
