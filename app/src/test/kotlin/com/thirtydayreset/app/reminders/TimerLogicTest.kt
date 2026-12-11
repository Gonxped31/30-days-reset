package com.thirtydayreset.app.reminders

import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import com.thirtydayreset.core.data.EndRequest
import kotlin.test.Test
import kotlin.test.assertEquals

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
