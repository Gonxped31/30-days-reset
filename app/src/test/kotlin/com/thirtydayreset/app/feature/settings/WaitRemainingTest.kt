package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.core.data.CoolingOff
import kotlin.test.Test
import kotlin.test.assertEquals

class WaitRemainingTest {
    @Test
    fun `a full wait reads 24 h 0 min`() {
        assertEquals(WaitRemaining(24, 0), WaitRemaining.ofMs(CoolingOff.WAIT_MS))
    }

    @Test
    fun `minutes round up so it never shows 0 early`() {
        assertEquals(WaitRemaining(0, 1), WaitRemaining.ofMs(1))
        assertEquals(WaitRemaining(1, 0), WaitRemaining.ofMs(60 * 60_000L - 1))
        assertEquals(WaitRemaining(0, 0), WaitRemaining.ofMs(0))
    }

    @Test
    fun `a finished wait reads 0 h 0 min`() {
        val clock = FakeSettingsClock()
        val request =
            com.thirtydayreset.core.data
                .EndRequest(clock.now, clock.elapsed, clock.boot)
        clock.advance(CoolingOff.WAIT_MS)
        assertEquals(WaitRemaining(0, 0), request.remaining(clock))
    }

    @Test
    fun `a reboot falls back to the wall clock`() {
        val clock = FakeSettingsClock()
        val request =
            com.thirtydayreset.core.data
                .EndRequest(clock.now, clock.elapsed, clock.boot)
        clock.now += 2 * 3_600_000L
        clock.elapsed = 1_000L // monotonic clock restarted
        clock.boot += 1
        assertEquals(WaitRemaining(22, 0), request.remaining(clock))
    }
}
