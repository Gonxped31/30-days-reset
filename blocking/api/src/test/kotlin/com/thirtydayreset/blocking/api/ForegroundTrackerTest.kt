package com.thirtydayreset.blocking.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ForegroundTrackerTest {
    private val own = "com.thirtydayreset.app"
    private val tiktok = "com.zhiliaoapp.musically"
    private val tracker = ForegroundTracker(own)
    private val locked = BlockConfig(resetActive = true, blockedPackages = setOf(tiktok), unlockedUntilEpochMs = null)

    private fun unlockedUntil(ms: Long) = locked.copy(unlockedUntilEpochMs = ms)

    @Test
    fun `relock blocks the blocked app that is still in front`() {
        tracker.onForeground(tiktok, unlockedUntil(2_000), nowEpochMs = 1_000)
        assertEquals(BlockDecision.Block(tiktok), tracker.onRelockDue(unlockedUntil(2_000), nowEpochMs = 2_000))
    }

    @Test
    fun `relock does nothing if the person already left`() {
        tracker.onForeground(tiktok, unlockedUntil(2_000), nowEpochMs = 1_000)
        tracker.onForeground("com.android.launcher3", unlockedUntil(2_000), nowEpochMs = 1_500)
        assertEquals(BlockDecision.Allow, tracker.onRelockDue(unlockedUntil(2_000), nowEpochMs = 2_000))
    }

    @Test
    fun `the notification shade over a blocked app does not hide it`() {
        tracker.onForeground(tiktok, unlockedUntil(2_000), nowEpochMs = 1_000)
        assertEquals(BlockDecision.Allow, tracker.onForeground("com.android.systemui", unlockedUntil(2_000), nowEpochMs = 1_200))
        assertEquals(tiktok, tracker.lastPackage)
        assertEquals(BlockDecision.Block(tiktok), tracker.onRelockDue(unlockedUntil(2_000), nowEpochMs = 2_000))
    }

    @Test
    fun `settings in front is not blocked and replaces the remembered app`() {
        tracker.onForeground(tiktok, unlockedUntil(2_000), nowEpochMs = 1_000)
        tracker.onForeground("com.android.settings", unlockedUntil(2_000), nowEpochMs = 1_500)
        assertEquals(BlockDecision.Allow, tracker.onRelockDue(unlockedUntil(2_000), nowEpochMs = 2_000))
    }

    @Test
    fun `nothing to relock before any app was seen`() {
        assertEquals(BlockDecision.Allow, tracker.onRelockDue(locked, nowEpochMs = 0))
    }

    @Test
    fun `relock is scheduled for the end of an open window only`() {
        assertEquals(2_000L, tracker.nextRelockAtMs(unlockedUntil(2_000), nowEpochMs = 1_000))
        assertNull(tracker.nextRelockAtMs(unlockedUntil(2_000), nowEpochMs = 2_000))
        assertNull(tracker.nextRelockAtMs(locked, nowEpochMs = 0))
        assertNull(tracker.nextRelockAtMs(unlockedUntil(2_000).copy(resetActive = false), nowEpochMs = 1_000))
    }

    @Test
    fun `if the reset ended while unlocked nothing is blocked at relock`() {
        tracker.onForeground(tiktok, unlockedUntil(2_000), nowEpochMs = 1_000)
        assertEquals(BlockDecision.Allow, tracker.onRelockDue(unlockedUntil(2_000).copy(resetActive = false), nowEpochMs = 2_000))
    }
}
