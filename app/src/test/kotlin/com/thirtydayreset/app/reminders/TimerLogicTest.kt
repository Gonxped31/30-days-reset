package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.EndRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimerLogicTest {
    private val hour = 3_600_000L
    private val day = CoolingOff.WAIT_MS

    private fun emergency(
        cancelled: Long? = null,
        consumed: Long? = null,
    ) = EmergencyRequest(1_000, 500, 3, 1_000 + day, cancelled, consumed)

    private fun emergencyAt(
        waitedMs: Long,
        request: EmergencyRequest? = emergency(),
    ) = TimerLogic.emergency(request, nowMs = 1_000 + waitedMs, nowElapsedMs = 500 + waitedMs, bootCount = 3)

    @Test
    fun `heads-up is booked one minute before the end`() {
        assertEquals(240_000L, UnlockTimerLogic.headsUpDelayMs(untilMs = 300_000, nowMs = 0))
    }

    @Test
    fun `heads-up with under a minute left goes out at once`() {
        assertEquals(0L, UnlockTimerLogic.headsUpDelayMs(untilMs = 50_000, nowMs = 0))
    }

    @Test
    fun `no heads-up when almost over, already over or never unlocked`() {
        assertNull(UnlockTimerLogic.headsUpDelayMs(untilMs = 10_000, nowMs = 0))
        assertNull(UnlockTimerLogic.headsUpDelayMs(untilMs = 1_000, nowMs = 5_000))
        assertNull(UnlockTimerLogic.headsUpDelayMs(untilMs = null, nowMs = 0))
    }

    @Test
    fun `a heads-up worker posts only near the end of the open window`() {
        assertTrue(UnlockTimerLogic.shouldPostHeadsUp(untilMs = 60_000, nowMs = 0))
        assertTrue(UnlockTimerLogic.shouldPostHeadsUp(untilMs = 30_000, nowMs = 0))
        assertFalse(UnlockTimerLogic.shouldPostHeadsUp(untilMs = 10_000, nowMs = 0)) // too late to help
        assertFalse(UnlockTimerLogic.shouldPostHeadsUp(untilMs = 300_000, nowMs = 0)) // a longer window replaced it
        assertFalse(UnlockTimerLogic.shouldPostHeadsUp(untilMs = 0, nowMs = 0)) // "Lock now" ended it
        assertFalse(UnlockTimerLogic.shouldPostHeadsUp(untilMs = null, nowMs = 0))
    }

    @Test
    fun `no request means nothing to do`() {
        assertEquals(TimerAction.Nothing, TimerLogic.emergency(null, 0, 0, 0))
        assertEquals(TimerAction.Nothing, TimerLogic.endReset(null, 0, 0, 0))
    }

    @Test
    fun `a cancelled or used emergency request is ignored`() {
        assertEquals(TimerAction.Nothing, emergencyAt(day + hour, emergency(cancelled = 5)))
        assertEquals(TimerAction.Nothing, emergencyAt(day + hour, emergency(consumed = 5)))
    }

    @Test
    fun `while waiting the emergency check runs again, at most an hour later`() {
        assertEquals(TimerAction.RunAgainIn(hour), emergencyAt(2 * hour))
        assertEquals(TimerAction.RunAgainIn(30 * 60_000L), emergencyAt(day - 30 * 60_000L))
    }

    @Test
    fun `when the wait is over the person is told`() {
        assertEquals(TimerAction.NotifyEmergencyReady, emergencyAt(day))
    }

    @Test
    fun `the end of the reset waits the same 24 hours`() {
        val request = EndRequest(1_000, 500, 3)
        assertEquals(TimerAction.RunAgainIn(hour), TimerLogic.endReset(request, 1_000 + hour, 500 + hour, 3))
        assertEquals(TimerAction.EndReset, TimerLogic.endReset(request, 1_000 + day, 500 + day, 3))
    }

    @Test
    fun `moving the clock forward does not end the reset early`() {
        val request = EndRequest(1_000, 500, 3)
        assertEquals(
            TimerAction.RunAgainIn(hour),
            TimerLogic.endReset(request, nowMs = 1_000 + 2 * day, nowElapsedMs = 500 + hour, bootCount = 3),
        )
    }
}
