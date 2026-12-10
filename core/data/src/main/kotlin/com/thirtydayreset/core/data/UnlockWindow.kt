package com.thirtydayreset.core.data

/** A timed unlock: a sticker or QR tap, or a ready emergency unlock, opens blocked apps for N minutes. */
object UnlockWindow {
    /** The durations offered in Settings > Unlock duration (ST-02). */
    val ALLOWED_MINUTES: List<Int> = listOf(5, 15, 30)
    const val DEFAULT_MINUTES: Int = 15

    fun endsAtMs(
        startedAtMs: Long,
        minutes: Int,
    ): Long {
        require(minutes in ALLOWED_MINUTES) { "unlock minutes must be one of $ALLOWED_MINUTES, was $minutes" }
        return startedAtMs + minutes * 60_000L
    }

    /** Open until, and not including, [untilMs]. A null window is closed. */
    fun isOpen(
        untilMs: Long?,
        nowMs: Long,
    ): Boolean = untilMs != null && nowMs < untilMs

    fun remainingMs(
        untilMs: Long?,
        nowMs: Long,
    ): Long = if (untilMs == null) 0 else (untilMs - nowMs).coerceAtLeast(0)
}
