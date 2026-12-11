package com.thirtydayreset.app.feature.emergency

import android.content.ContentResolver
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The monotonic clock (`SystemClock.elapsedRealtime()`), injected so tests can move it. */
fun interface ElapsedRealtimeSource {
    fun elapsedRealtimeMs(): Long

    companion object {
        val System = ElapsedRealtimeSource { SystemClock.elapsedRealtime() }
    }
}

/** `Settings.Global.BOOT_COUNT`, injected so tests can simulate a reboot. */
fun interface BootCountSource {
    fun bootCount(): Int

    companion object {
        fun system(resolver: ContentResolver) = BootCountSource { Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0) }
    }
}

/** Emits at once, then every [periodMs] while collected. Collect it only while the screen is visible. */
internal fun ticker(periodMs: Long = 1_000L): Flow<Unit> =
    flow {
        while (true) {
            emit(Unit)
            delay(periodMs)
        }
    }
