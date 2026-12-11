package com.thirtydayreset.app.feature.emergency

import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.EmergencyRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class EmergencyStatusTest {
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun request(
        cancelledAtMs: Long? = null,
        consumedAtMs: Long? = null,
    ) = EmergencyRequest(
        requestedAtMs = 1_000_000L,
        requestedElapsedRealtimeMs = 500L,
        requestedBootCount = 3,
        readyAtMs = 1_000_000L + CoolingOff.WAIT_MS,
        cancelledAtMs = cancelledAtMs,
        consumedAtMs = consumedAtMs,
    )

    @Test
    fun `no request, a cancelled one and a used one are all none`() {
        assertEquals(EmergencyStatus.None, emergencyStatus(null, 0, 0, 3))
        assertEquals(EmergencyStatus.None, emergencyStatus(request(cancelledAtMs = 2_000_000L), 3_000_000L, 2_000L, 3))
        assertEquals(EmergencyStatus.None, emergencyStatus(request(consumedAtMs = 2_000_000L), 3_000_000L, 2_000L, 3))
    }

    @Test
    fun `an open request waits the full day`() {
        val status = emergencyStatus(request(), nowMs = 1_000_000L, nowElapsedMs = 500L, bootCount = 3)
        assertEquals(EmergencyStatus.Waiting(CoolingOff.WAIT_MS), status)
    }

    @Test
    fun `ready exactly at 24 hours and stays ready after`() {
        val atWait = emergencyStatus(request(), 1_000_000L + CoolingOff.WAIT_MS, 500L + CoolingOff.WAIT_MS, 3)
        val later = emergencyStatus(request(), 1_000_000L + 3 * CoolingOff.WAIT_MS, 500L + 3 * CoolingOff.WAIT_MS, 3)
        assertEquals(EmergencyStatus.Ready, atWait)
        assertEquals(EmergencyStatus.Ready, later)
    }

    @Test
    fun `moving the clock forward does not shorten the wait without a reboot`() {
        val status = emergencyStatus(request(), nowMs = 1_000_000L + 30 * hour, nowElapsedMs = 500L + hour, bootCount = 3)
        assertEquals(EmergencyStatus.Waiting(CoolingOff.WAIT_MS - hour), status)
    }

    @Test
    fun `after a reboot the wall clock decides`() {
        val status = emergencyStatus(request(), nowMs = 1_000_000L + 25 * hour, nowElapsedMs = 10L, bootCount = 4)
        assertEquals(EmergencyStatus.Ready, status)
    }

    @Test
    fun `remaining time rounds up to whole minutes`() {
        assertEquals(HoursMinutes(24, 0), HoursMinutes.ofRemainingMs(CoolingOff.WAIT_MS))
        assertEquals(HoursMinutes(23, 41), HoursMinutes.ofRemainingMs(23 * hour + 40 * minute + 1))
        assertEquals(HoursMinutes(0, 1), HoursMinutes.ofRemainingMs(1))
        assertEquals(HoursMinutes(1, 0), HoursMinutes.ofRemainingMs(hour))
        assertEquals(HoursMinutes(0, 0), HoursMinutes.ofRemainingMs(0))
        assertEquals(HoursMinutes(0, 0), HoursMinutes.ofRemainingMs(-5))
    }
}
