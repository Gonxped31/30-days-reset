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

/** The notifications that go with an unlock window. Pure, so the timing is unit-tested. */
object UnlockTimerLogic {
    /** The heads-up comes this long before the apps lock again. */
    const val HEADS_UP_BEFORE_MS: Long = 60_000

    /** With less than this left, a heads-up is no use any more. */
    const val HEADS_UP_MIN_REMAINING_MS: Long = 15_000

    /** True while the unlock window [untilMs] has not ended yet. */
    fun isOpen(
        untilMs: Long?,
        nowMs: Long,
    ): Boolean = untilMs != null && untilMs > nowMs

    /** How long to wait before the heads-up (0 = now), or null when there is no point in sending one. */
    fun headsUpDelayMs(
        untilMs: Long?,
        nowMs: Long,
    ): Long? {
        if (untilMs == null) return null
        val remaining = untilMs - nowMs
        if (remaining <= HEADS_UP_MIN_REMAINING_MS) return null
        return (remaining - HEADS_UP_BEFORE_MS).coerceAtLeast(0)
    }

    /**
     * The worker posts only when the latest window is still open and close to its end. A window that
     * ended early ("Lock now") or was replaced by a longer one is not the one this heads-up was for.
     */
    fun shouldPostHeadsUp(
        untilMs: Long?,
        nowMs: Long,
    ): Boolean {
        if (untilMs == null) return false
        val remaining = untilMs - nowMs
        return remaining > HEADS_UP_MIN_REMAINING_MS && remaining <= HEADS_UP_BEFORE_MS + 10_000
    }
}
