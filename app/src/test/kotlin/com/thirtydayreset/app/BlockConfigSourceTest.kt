package com.thirtydayreset.app

import app.cash.turbine.test
import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.FakeUnlockRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlockConfigSourceTest {
    private val start = LocalDate.parse("2027-01-02")

    @Test
    fun `no plan blocks nothing`() {
        assertFalse(toBlockConfig(null, setOf("a.b"), null).resetActive)
    }

    @Test
    fun `only an active reset blocks`() =
        runTest {
            val reset = FakeResetRepository()
            reset.startPlan(start, unlockMinutes = 15)
            blockConfigFlow(reset, FakeBlockedAppRepository(), FakeUnlockRepository()).test {
                assertTrue(awaitItem().resetActive)
                reset.markPaused()
                assertFalse(awaitItem().resetActive)
                reset.markResumed()
                assertTrue(awaitItem().resetActive)
                reset.markEnded(atMs = 5)
                assertFalse(awaitItem().resetActive)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `blocked apps and the unlock window flow into the config`() =
        runTest {
            val reset = FakeResetRepository().also { it.startPlan(start, unlockMinutes = 15) }
            val apps = FakeBlockedAppRepository()
            val unlocks = FakeUnlockRepository()
            blockConfigFlow(reset, apps, unlocks).test {
                assertEquals(BlockConfig(true, emptySet(), null), awaitItem())
                apps.add("com.zhiliaoapp.musically", "TikTok")
                assertEquals(setOf("com.zhiliaoapp.musically"), awaitItem().blockedPackages)
                unlocks.startUnlock(startedAtMs = 1_000, endsAtMs = 901_000, source = UnlockSource.KEY)
                assertEquals(901_000L, awaitItem().unlockedUntilEpochMs)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `without access an active reset blocks nothing and access returning resumes it`() =
        runTest {
            val reset = FakeResetRepository().also { it.startPlan(start, unlockMinutes = 15) }
            val apps = FakeBlockedAppRepository().also { it.add("a.b", "A") }
            val access = MutableStateFlow(true)
            blockConfigFlow(reset, apps, FakeUnlockRepository(), access).test {
                assertTrue(awaitItem().resetActive)
                access.value = false
                val paused = awaitItem()
                assertFalse(paused.resetActive)
                assertEquals(setOf("a.b"), paused.blockedPackages)
                assertEquals(ResetStatus.ACTIVE, reset.getPlan()?.status)
                access.value = true
                assertTrue(awaitItem().resetActive)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `keeping blocking blocks with access and a break does not`() =
        runTest {
            val reset = FakeResetRepository().also { it.startPlan(start, unlockMinutes = 15) }
            reset.markKeptBlocking()
            assertTrue(toBlockConfig(reset.getPlan(), setOf("a.b"), null).resetActive)
            assertFalse(toBlockConfig(reset.getPlan(), setOf("a.b"), null, hasAccess = false).resetActive)
            reset.markCompleted(atMs = 5)
            assertFalse(toBlockConfig(reset.getPlan(), setOf("a.b"), null).resetActive)
        }

    @Test
    fun `access alone never blocks a reset that is not running`() =
        runTest {
            val reset = FakeResetRepository().also { it.startPlan(start, unlockMinutes = 15) }
            reset.markEnded(atMs = 5)
            assertFalse(toBlockConfig(reset.getPlan(), setOf("a.b"), null, hasAccess = true).resetActive)
        }
}
