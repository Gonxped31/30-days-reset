package com.thirtydayreset.app.feature.emergency

import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest

/** Where the person's emergency unlock stands, from the stored request and the clocks. */
internal sealed interface EmergencyStatus {
    /** No open request (never asked, cancelled or used). */
    data object None : EmergencyStatus

    data class Waiting(
        val remainingMs: Long,
    ) : EmergencyStatus

    /** The wait is over. It stays ready until it is used or cancelled. */
    data object Ready : EmergencyStatus
}

internal fun emergencyStatus(
    request: EmergencyRequest?,
    nowMs: Long,
    nowElapsedMs: Long,
    bootCount: Int,
): EmergencyStatus {
    if (request == null || !request.isOpen) return EmergencyStatus.None
    val cooling = CoolingOff.Request(request.requestedAtMs, request.requestedElapsedRealtimeMs, request.requestedBootCount)
    return when (val state = CoolingOff.state(cooling, nowMs, nowElapsedMs, bootCount)) {
        CoolingOff.State.Ready -> EmergencyStatus.Ready
        is CoolingOff.State.Waiting -> EmergencyStatus.Waiting(state.remainingMs)
    }
}

/** Splits a wait into "{h} h {m} min". Rounds up, so a wait that isn't over never shows "0 h 0 min". */
data class HoursMinutes(
    val hours: Int,
    val minutes: Int,
) {
    companion object {
        fun ofRemainingMs(remainingMs: Long): HoursMinutes {
            val totalMinutes = ((remainingMs.coerceAtLeast(0) + 59_999L) / 60_000L).toInt()
            return HoursMinutes(totalMinutes / 60, totalMinutes % 60)
        }
    }
}
