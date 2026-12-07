package com.thirtydayreset.blocking.api

import kotlin.test.Test
import kotlin.test.assertEquals

class BlockDeciderTest {
    private val own = "com.thirtydayreset.app"
    private val active =
        BlockConfig(resetActive = true, blockedPackages = setOf("com.zhiliaoapp.musically"), unlockedUntilEpochMs = null)

    @Test
    fun `blocks a blocked app when no unlock window`() {
        assertEquals(
            BlockDecision.Block("com.zhiliaoapp.musically"),
            BlockDecider.decide("com.zhiliaoapp.musically", own, active, nowEpochMs = 1_000),
        )
    }

    @Test
    fun `allows a blocked app inside the unlock window`() {
        val unlocked = active.copy(unlockedUntilEpochMs = 2_000)
        assertEquals(BlockDecision.Allow, BlockDecider.decide("com.zhiliaoapp.musically", own, unlocked, nowEpochMs = 1_999))
    }

    @Test
    fun `blocks again once the unlock window ends`() {
        val unlocked = active.copy(unlockedUntilEpochMs = 2_000)
        assertEquals(
            BlockDecision.Block("com.zhiliaoapp.musically"),
            BlockDecider.decide("com.zhiliaoapp.musically", own, unlocked, nowEpochMs = 2_000),
        )
    }

    @Test
    fun `never blocks settings even if misconfigured`() {
        val bad = active.copy(blockedPackages = setOf("com.android.settings"))
        assertEquals(BlockDecision.Allow, BlockDecider.decide("com.android.settings", own, bad, nowEpochMs = 1_000))
    }

    @Test
    fun `never blocks this app or its debug variant`() {
        val bad = active.copy(blockedPackages = setOf(own, "$own.debug"))
        assertEquals(BlockDecision.Allow, BlockDecider.decide("$own.debug", own, bad, nowEpochMs = 1_000))
    }

    @Test
    fun `allows everything when no reset is active`() {
        assertEquals(
            BlockDecision.Allow,
            BlockDecider.decide("com.zhiliaoapp.musically", own, BlockConfig.Inactive, nowEpochMs = 1_000),
        )
    }
}
