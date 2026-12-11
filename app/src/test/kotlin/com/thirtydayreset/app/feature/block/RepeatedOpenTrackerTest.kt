package com.thirtydayreset.app.feature.block

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RepeatedOpenTrackerTest {
    private val minute = 60_000L

    @Test
    fun `the third open within ten minutes is a repeated one`() {
        val tracker = RepeatedOpenTracker()
        assertFalse(tracker.record(0))
        assertFalse(tracker.record(4 * minute))
        assertTrue(tracker.record(9 * minute))
    }

    @Test
    fun `opens older than ten minutes stop counting`() {
        val tracker = RepeatedOpenTracker()
        tracker.record(0)
        tracker.record(minute)
        assertFalse(tracker.record(10 * minute + 1))
    }

    @Test
    fun `an open exactly ten minutes old no longer counts`() {
        val tracker = RepeatedOpenTracker()
        tracker.record(0)
        tracker.record(minute)
        assertFalse(tracker.record(10 * minute))
    }

    @Test
    fun `a clock moved back does not keep stale opens`() {
        val tracker = RepeatedOpenTracker()
        tracker.record(100 * minute)
        tracker.record(101 * minute)
        assertFalse(tracker.record(0))
    }
}
