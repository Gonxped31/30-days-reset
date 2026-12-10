package com.thirtydayreset.core.data

/**
 * The 24-hour wait used by "Emergency unlock" and "End my reset" (docs/product-spec.md, Q2).
 *
 * The request stores the wall-clock time, the monotonic clock (`SystemClock.elapsedRealtime()`)
 * and the boot count (`Settings.Global.BOOT_COUNT`). Changing the phone's clock must not shorten
 * the wait, so while the phone hasn't rebooted the shorter of the two measurements wins. After a
 * reboot the monotonic clock restarts and can't be compared, so the wall clock is used. That is
 * the one case where moving the clock forward can shorten the wait. It is accepted for v1.
 */
object CoolingOff {
    const val WAIT_MS: Long = 24L * 60 * 60 * 1000

    data class Request(
        val requestedAtMs: Long,
        val requestedElapsedMs: Long,
        val requestedBootCount: Int,
    )

    sealed interface State {
        /** The wait is over. It stays ready until it is used or cancelled. */
        data object Ready : State

        data class Waiting(
            val remainingMs: Long,
        ) : State
    }

    fun waitedMs(
        request: Request,
        nowMs: Long,
        nowElapsedMs: Long,
        currentBootCount: Int,
    ): Long {
        val wall = (nowMs - request.requestedAtMs).coerceAtLeast(0)
        if (currentBootCount != request.requestedBootCount) return wall
        val elapsed = (nowElapsedMs - request.requestedElapsedMs).coerceAtLeast(0)
        return minOf(wall, elapsed)
    }

    fun state(
        request: Request,
        nowMs: Long,
        nowElapsedMs: Long,
        currentBootCount: Int,
    ): State {
        val waited = waitedMs(request, nowMs, nowElapsedMs, currentBootCount)
        return if (waited >= WAIT_MS) State.Ready else State.Waiting(remainingMs = WAIT_MS - waited)
    }

    /** When to schedule the "ready" notification. Re-check [state] when it fires and reschedule if still waiting. */
    fun nominalReadyAtMs(request: Request): Long = request.requestedAtMs + WAIT_MS
}
