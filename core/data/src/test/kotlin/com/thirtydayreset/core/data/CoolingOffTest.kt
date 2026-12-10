package com.thirtydayreset.core.data

import kotlin.test.Test
import kotlin.test.assertEquals

class CoolingOffTest {
    private val hour = 3_600_000L
    private val request = CoolingOff.Request(requestedAtMs = 1_000_000, requestedElapsedMs = 500_000, requestedBootCount = 7)

    private fun state(
        waitedWall: Long,
        waitedElapsed: Long = waitedWall,
        boot: Int = 7,
    ) = CoolingOff.state(
        request,
        nowMs = request.requestedAtMs + waitedWall,
        nowElapsedMs = request.requestedElapsedMs + waitedElapsed,
        currentBootCount = boot,
    )

    @Test
    fun `right after the request the full wait remains`() {
        assertEquals(CoolingOff.State.Waiting(24 * hour), state(0))
    }

    @Test
    fun `one millisecond before 24 hours is still waiting`() {
        assertEquals(CoolingOff.State.Waiting(1), state(24 * hour - 1))
    }

    @Test
    fun `exactly 24 hours is ready`() {
        assertEquals(CoolingOff.State.Ready, state(24 * hour))
    }

    @Test
    fun `moving the clock forward does not shorten the wait`() {
        // Wall clock jumped 30 h ahead, but only 2 h really passed.
        assertEquals(CoolingOff.State.Waiting(22 * hour), state(waitedWall = 30 * hour, waitedElapsed = 2 * hour))
    }

    @Test
    fun `moving the clock back lengthens the wait instead of breaking it`() {
        assertEquals(CoolingOff.State.Waiting(24 * hour), state(waitedWall = -5 * hour, waitedElapsed = 3 * hour))
    }

    @Test
    fun `after a reboot the wall clock decides`() {
        assertEquals(CoolingOff.State.Ready, state(waitedWall = 25 * hour, waitedElapsed = 1 * hour, boot = 8))
        assertEquals(CoolingOff.State.Waiting(20 * hour), state(waitedWall = 4 * hour, waitedElapsed = 100 * hour, boot = 8))
    }

    @Test
    fun `nominal ready time is request plus 24 hours`() {
        assertEquals(1_000_000 + 24 * hour, CoolingOff.nominalReadyAtMs(request))
    }
}
