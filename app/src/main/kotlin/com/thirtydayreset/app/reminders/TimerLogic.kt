package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.EndRequest

/** What a timer worker should do when it runs. Pure, so the 24-hour rules are unit-tested. */
sealed interface TimerAction {
    data object Nothing : TimerAction

    /** The emergency unlock is ready: tell the person. */
    data object NotifyEmergencyReady : TimerAction

    /** The end-my-reset wait is over: stop blocking for good. */
    data object EndReset : TimerAction

    /** Not yet. Check again after [delayMs]. */
    data class RunAgainIn(
        val delayMs: Long,
    ) : TimerAction
}

object TimerLogic {
    /** Re-check no later than this even if the wait looks longer, in case a clock changed. */
    const val MAX_RECHECK_MS: Long = 60L * 60 * 1000

    fun emergency(
        request: EmergencyRequest?,
        nowMs: Long,
        nowElapsedMs: Long,
        bootCount: Int,
    ): TimerAction {
        if (request == null || !request.isOpen) return TimerAction.Nothing
        val cooling = CoolingOff.Request(request.requestedAtMs, request.requestedElapsedRealtimeMs, request.requestedBootCount)
        return when (val state = CoolingOff.state(cooling, nowMs, nowElapsedMs, bootCount)) {
            CoolingOff.State.Ready -> TimerAction.NotifyEmergencyReady
            is CoolingOff.State.Waiting -> TimerAction.RunAgainIn(state.remainingMs.coerceAtMost(MAX_RECHECK_MS))
        }
    }

    fun endReset(
        request: EndRequest?,
        nowMs: Long,
        nowElapsedMs: Long,
        bootCount: Int,
    ): TimerAction {
        if (request == null) return TimerAction.Nothing
        val cooling = CoolingOff.Request(request.requestedAtMs, request.requestedElapsedRealtimeMs, request.requestedBootCount)
        return when (val state = CoolingOff.state(cooling, nowMs, nowElapsedMs, bootCount)) {
            CoolingOff.State.Ready -> TimerAction.EndReset
            is CoolingOff.State.Waiting -> TimerAction.RunAgainIn(state.remainingMs.coerceAtMost(MAX_RECHECK_MS))
        }
    }
}
