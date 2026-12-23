package com.thirtydayreset.core.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeRepositoriesTest {
    @Test
    fun `keeping blocking can follow a break and be ended or followed by a break`() =
        runTest {
            val repo = FakeResetRepository()
            repo.startPlan(LocalDate.parse("2027-01-02"), 15)
            repo.markCompleted(1)
            repo.markKeptBlocking()
            assertEquals(ResetStatus.KEPT_BLOCKING, repo.getPlan()?.status)
            repo.markCompleted(2)
            assertEquals(ResetStatus.COMPLETED, repo.getPlan()?.status)
            repo.markKeptBlocking()
            repo.markEnded(3)
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
            repo.markKeptBlocking()
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
        }

    private val clock = Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC)
    private val day1 = LocalDate.of(2026, 12, 1)

    @Test
    fun `reset plan starts active and follows allowed transitions`() =
        runTest {
            val repo = FakeResetRepository()
            assertNull(repo.getPlan())
            repo.startPlan(day1, unlockMinutes = 15)
            assertEquals(ResetStatus.ACTIVE, repo.getPlan()?.status)
            assertEquals(30, repo.getPlan()?.lengthDays)

            repo.markPaused()
            assertEquals(ResetStatus.PAUSED, repo.observePlan().first()?.status)
            repo.markResumed()
            assertEquals(ResetStatus.ACTIVE, repo.getPlan()?.status)

            repo.markEnded(5_000)
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
            assertEquals(5_000L, repo.getPlan()?.endedAt)

            // Final states do not change.
            repo.markResumed()
            repo.markPaused()
            repo.markCompleted(9_000)
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
            assertEquals(5_000L, repo.getPlan()?.endedAt)
        }

    @Test
    fun `unlock minutes are limited to 5, 15 and 30`() =
        runTest {
            val repo = FakeResetRepository()
            assertFailsWith<IllegalArgumentException> { repo.startPlan(day1, unlockMinutes = 10) }
            repo.startPlan(day1, unlockMinutes = 5)
            repo.setUnlockMinutes(30)
            assertEquals(30, repo.getPlan()?.unlockMinutes)
            assertFailsWith<IllegalArgumentException> { repo.setUnlockMinutes(1) }
        }

    @Test
    fun `end request stores raw fields and is cleared by cancel and by ending`() =
        runTest {
            val repo = FakeResetRepository()
            repo.startPlan(day1, 15)
            assertNull(repo.observeEndRequest().first())

            repo.requestEnd(requestedAtMs = 10, requestedElapsedRealtimeMs = 20, requestedBootCount = 7)
            assertEquals(EndRequest(10, 20, 7), repo.observeEndRequest().first())

            repo.cancelEnd()
            assertNull(repo.observeEndRequest().first())

            repo.requestEnd(11, 21, 8)
            repo.markEnded(99)
            assertNull(repo.observeEndRequest().first())
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
        }

    @Test
    fun `starting a new plan clears an old end request`() =
        runTest {
            val repo = FakeResetRepository()
            repo.startPlan(day1, 15)
            repo.requestEnd(1, 2, 3)
            repo.startPlan(day1.plusDays(40), 15)
            assertNull(repo.observeEndRequest().first())
        }

    @Test
    fun `blocked apps add remove and relabel`() =
        runTest {
            val repo = FakeBlockedAppRepository(clock)
            repo.add("com.example.a", "A")
            repo.add("com.example.b", "B")
            repo.add("com.example.a", "A2")
            assertEquals(setOf("com.example.a", "com.example.b"), repo.observePackages().first())
            val apps = repo.observeApps().first()
            assertEquals(listOf("A2", "B"), apps.map { it.label })
            assertEquals(1_000L, apps.first().addedAt)

            repo.remove("com.example.a")
            assertEquals(setOf("com.example.b"), repo.observePackages().first())
            assertFailsWith<IllegalArgumentException> { repo.add(" ", "x") }
        }

    @Test
    fun `key pairing replaces, matches ignoring case, and clears`() =
        runTest {
            val repo = FakeKeyRepository(clock)
            assertFalse(repo.matches("abc"))
            repo.pair(KeyKind.NFC_TAG, "AB12CD")
            assertTrue(repo.matches("ab12cd"))
            assertFalse(repo.matches("ab12ce"))

            repo.pair(KeyKind.QR_CODE, "ffff")
            assertEquals(KeyKind.QR_CODE, repo.getKey()?.kind)
            assertFalse(repo.matches("ab12cd"))

            repo.clear()
            assertNull(repo.observeKey().first())
            assertFalse(repo.matches("ffff"))
        }

    @Test
    fun `setBlockScreenLines changes only the lines`() =
        runTest {
            val repo = FakeLetterRepository(clock)
            repo.setBlockScreenLines(LetterKind.DAY1, listOf("nothing to change")) // no letter: no-op
            assertNull(repo.get(LetterKind.DAY1))

            repo.save(LetterKind.DAY1, "body", day1.plusDays(30), listOf("one"))
            repo.markOpened(LetterKind.DAY1, 100)
            val before = repo.get(LetterKind.DAY1)!!

            repo.setBlockScreenLines(LetterKind.DAY1, listOf("two"))
            assertEquals(before.copy(blockScreenLines = listOf("two")), repo.get(LetterKind.DAY1))
            assertEquals(listOf("two"), repo.observeBlockScreenLines().first())
        }

    @Test
    fun `rewrite replaces and reseals one letter, markOpened keeps the first time`() =
        runTest {
            val repo = FakeLetterRepository(clock)
            assertEquals(emptyList(), repo.observeBlockScreenLines().first())

            val id = repo.save(LetterKind.DAY1, "body", day1.plusDays(30), listOf("one", "two"))
            assertEquals(listOf("one", "two"), repo.observeBlockScreenLines().first())

            repo.markOpened(LetterKind.DAY1, 100)
            repo.markOpened(LetterKind.DAY1, 200)
            assertEquals(100L, repo.get(LetterKind.DAY1)?.openedAt)

            repo.rewrite(id, "new body", day1.plusDays(30), listOf("three"))
            val letter = repo.observe(LetterKind.DAY1).first()
            assertEquals("new body", letter?.body)
            assertNull(letter?.openedAt)
            assertEquals(listOf("three"), repo.observeBlockScreenLines().first())
        }

    @Test
    fun `a new letter becomes the current one and earlier letters stay as they were`() =
        runTest {
            val repo = FakeLetterRepository(clock)
            repo.save(LetterKind.DAY1, "first", day1, listOf("one"))
            repo.markOpened(LetterKind.DAY1, 100)
            val first = repo.get(LetterKind.DAY1)!!

            repo.save(LetterKind.DAY1, "second", day1.plusDays(30), listOf("two"))
            repo.setBlockScreenLines(LetterKind.DAY1, listOf("changed"))
            repo.markOpened(LetterKind.DAY1, 200)

            val all = repo.observeAll().first()
            assertEquals(listOf("second", "first"), all.map { it.body })
            assertEquals(first, all[1])
            assertEquals(all[0], repo.get(LetterKind.DAY1))
            assertEquals(200L, all[0].openedAt)
            assertEquals(listOf("changed"), repo.observeBlockScreenLines().first())
        }

    @Test
    fun `check-in upserts by date and feeds the progress calculator`() =
        runTest {
            val repo = FakeCheckInRepository(clock)
            repo.checkIn(day1, CheckInMood.MISSED)
            repo.checkIn(day1, CheckInMood.KEPT, note = "good")
            repo.checkIn(day1.plusDays(1), CheckInMood.MOSTLY)

            val all = repo.observeAll().first()
            assertEquals(mapOf(day1 to CheckInMood.KEPT, day1.plusDays(1) to CheckInMood.MOSTLY), all)
            assertEquals("good", repo.get(day1)?.note)
            assertNull(repo.get(day1.plusDays(5)))

            val progress = ProgressCalculator.compute(day1, all, today = day1.plusDays(1))
            assertEquals(2, progress.daysKept)
        }

    @Test
    fun `unlock window follows the latest start and counts events`() =
        runTest {
            val repo = FakeUnlockRepository()
            assertNull(repo.observeUnlockedUntil().first())
            assertEquals(0, repo.observeUnlockCount().first())

            repo.startUnlock(1_000, 2_000, UnlockSource.KEY)
            repo.startUnlock(5_000, 5_500, UnlockSource.EMERGENCY)
            assertEquals(5_500L, repo.observeUnlockedUntil().first())
            assertEquals(2, repo.observeUnlockCount().first())
            assertFailsWith<IllegalArgumentException> { repo.startUnlock(10, 10, UnlockSource.KEY) }
        }

    @Test
    fun `endUnlock closes the latest window without adding an event`() =
        runTest {
            val repo = FakeUnlockRepository()
            repo.endUnlock(500) // nothing to end
            assertNull(repo.observeUnlockedUntil().first())

            repo.startUnlock(1_000, 9_000, UnlockSource.KEY)
            repo.endUnlock(4_000)
            assertEquals(4_000L, repo.observeUnlockedUntil().first())
            assertEquals(1, repo.observeUnlockCount().first())

            repo.endUnlock(6_000) // already ended by then: unchanged
            assertEquals(4_000L, repo.observeUnlockedUntil().first())

            repo.startUnlock(10_000, 20_000, UnlockSource.KEY)
            repo.endUnlock(5_000) // never ends before it started
            assertEquals(10_000L, repo.observeUnlockedUntil().first())
        }

    @Test
    fun `emergency request keeps raw fields and tracks cancel and consume`() =
        runTest {
            val repo = FakeUnlockRepository()
            assertNull(repo.observeEmergency().first())

            repo.requestEmergency(requestedAtMs = 100, requestedElapsedRealtimeMs = 50, requestedBootCount = 4, readyAtMs = 900)
            val first = repo.observeEmergency().first()
            assertEquals(EmergencyRequest(100, 50, 4, 900, null, null), first)
            assertTrue(first!!.isOpen)

            repo.cancelEmergency(200)
            assertEquals(200L, repo.observeEmergency().first()?.cancelledAtMs)
            assertFalse(repo.observeEmergency().first()!!.isOpen)

            repo.requestEmergency(300, 150, 4, 1_000)
            repo.consumeEmergency(1_100)
            val consumed = repo.observeEmergency().first()
            assertEquals(1_100L, consumed?.consumedAtMs)
            assertNull(consumed?.cancelledAtMs)

            // Nothing open any more, so cancel and consume change nothing.
            repo.cancelEmergency(2_000)
            assertNull(repo.observeEmergency().first()?.cancelledAtMs)
        }

    @Test
    fun `a new emergency request cancels one still open`() =
        runTest {
            val repo = FakeUnlockRepository()
            repo.requestEmergency(100, 1, 1, 900)
            repo.requestEmergency(200, 2, 1, 1_000)
            val latest = repo.observeEmergency().first()
            assertEquals(200L, latest?.requestedAtMs)
            assertTrue(latest!!.isOpen)
        }
}
