package com.thirtydayreset.core.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Writes and reads every entity through the real encrypted database. Needs a device or emulator. */
class RepositoriesRoundTripTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000), ZoneOffset.UTC)
    private val dbName = "roundtrip-${System.nanoTime()}.db"
    private lateinit var db: ResetDatabase
    private val day1 = LocalDate.of(2026, 12, 1)

    @Before
    fun open() {
        db = ResetDatabase.build(context, dbName, ByteArray(32).also(SecureRandom()::nextBytes))
    }

    @After
    fun close() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun resetPlan() =
        runBlocking {
            val repo = RoomResetRepository(db.resetPlanDao())
            assertNull(repo.getPlan())
            repo.startPlan(day1, unlockMinutes = 15)
            assertEquals(ResetPlan(day1, 30, 15, ResetStatus.ACTIVE, null), repo.observePlan().first())

            repo.setUnlockMinutes(5)
            repo.markPaused()
            assertEquals(ResetStatus.PAUSED, repo.getPlan()?.status)
            repo.markResumed()
            repo.markEnded(1234)
            val ended = repo.getPlan()
            assertEquals(ResetStatus.ENDED, ended?.status)
            assertEquals(1234L, ended?.endedAt)
            assertEquals(5, ended?.unlockMinutes)

            repo.markResumed()
            assertEquals(ResetStatus.ENDED, repo.getPlan()?.status)
        }

    @Test
    fun endRequest() =
        runBlocking {
            val repo = RoomResetRepository(db.resetPlanDao())
            repo.startPlan(day1, 15)
            repo.requestEnd(requestedAtMs = 10, requestedElapsedRealtimeMs = 20, requestedBootCount = 7)
            assertEquals(EndRequest(10, 20, 7), repo.observeEndRequest().first())
            repo.requestEnd(11, 21, 8)
            assertEquals(EndRequest(11, 21, 8), repo.observeEndRequest().first())
            repo.cancelEnd()
            assertNull(repo.observeEndRequest().first())

            repo.requestEnd(12, 22, 9)
            repo.markEnded(99)
            assertNull(repo.observeEndRequest().first())
        }

    @Test
    fun blockedApps() =
        runBlocking {
            val repo = RoomBlockedAppRepository(db.blockedAppDao(), clock)
            repo.add("com.example.a", "A")
            repo.add("com.example.b", "B")
            repo.add("com.example.a", "A renamed")
            assertEquals(setOf("com.example.a", "com.example.b"), repo.observePackages().first())
            val apps = repo.observeApps().first()
            assertEquals(2, apps.size)
            assertEquals("A renamed", apps.first { it.packageName == "com.example.a" }.label)
            assertEquals(1_700_000_000_000L, apps.first().addedAt)

            repo.remove("com.example.a")
            assertEquals(setOf("com.example.b"), repo.observePackages().first())
        }

    @Test
    fun pairedKey() =
        runBlocking {
            val repo = RoomKeyRepository(db.pairedKeyDao(), clock)
            assertNull(repo.getKey())
            assertFalse(repo.matches("abc"))

            repo.pair(KeyKind.NFC_TAG, "AB12CD")
            assertEquals(PairedKey(KeyKind.NFC_TAG, "AB12CD", 1_700_000_000_000L), repo.observeKey().first())
            assertTrue(repo.matches("ab12cd"))
            assertFalse(repo.matches("ab12ce"))

            repo.pair(KeyKind.QR_CODE, "ffff")
            assertEquals(KeyKind.QR_CODE, repo.getKey()?.kind)

            repo.clear()
            assertNull(repo.getKey())
        }

    @Test
    fun setBlockScreenLinesChangesOnlyTheLines() =
        runBlocking {
            val repo = RoomLetterRepository(db.letterDao(), clock)
            repo.setBlockScreenLines(LetterKind.DAY1, listOf("nothing to change")) // no letter: no-op
            assertNull(repo.get(LetterKind.DAY1))

            repo.save(LetterKind.DAY1, "body", day1.plusDays(30), listOf("one"))
            repo.markOpened(LetterKind.DAY1, 100)
            val before = repo.get(LetterKind.DAY1)!!

            val lines = listOf("two \"quoted\"")
            repo.setBlockScreenLines(LetterKind.DAY1, lines)
            assertEquals(before.copy(blockScreenLines = lines), repo.get(LetterKind.DAY1))
            assertEquals(lines, repo.observeBlockScreenLines().first())
        }

    @Test
    fun letter() =
        runBlocking {
            val repo = RoomLetterRepository(db.letterDao(), clock)
            assertEquals(emptyList(), repo.observeBlockScreenLines().first())

            val lines = listOf("You can do this.", "Quote \" and \\ and\nnewline")
            repo.save(LetterKind.DAY1, "Dear me,\nstay with it.", day1.plusDays(30), lines)
            val saved = repo.get(LetterKind.DAY1)!!
            assertEquals("Dear me,\nstay with it.", saved.body)
            assertEquals(day1.plusDays(30), saved.unlockOn)
            assertEquals(lines, saved.blockScreenLines)
            assertNull(saved.openedAt)
            assertEquals(lines, repo.observeBlockScreenLines().first())

            repo.markOpened(LetterKind.DAY1, 500)
            repo.markOpened(LetterKind.DAY1, 900)
            assertEquals(500L, repo.observe(LetterKind.DAY1).first()?.openedAt)

            val first = repo.get(LetterKind.DAY1)!!
            val id = repo.save(LetterKind.DAY1, "second", day1.plusDays(30), listOf("two"))
            repo.markOpened(LetterKind.DAY1, 700)
            repo.rewrite(id, "second, edited", day1.plusDays(31), listOf("two"))
            assertNull(repo.get(LetterKind.DAY1)?.openedAt)
            repo.setBlockScreenLines(LetterKind.DAY1, listOf("only"))

            assertEquals(listOf("second, edited", first.body), repo.observeAll().first().map { it.body })
            assertEquals(first, repo.observeAll().first().last())
            assertEquals(listOf("only"), repo.observeBlockScreenLines().first())
        }

    @Test
    fun checkIns() =
        runBlocking {
            val repo = RoomCheckInRepository(db.checkInDao(), clock)
            repo.checkIn(day1, CheckInMood.MISSED)
            repo.checkIn(day1, CheckInMood.KEPT, note = "good day")
            repo.checkIn(day1.plusDays(1), CheckInMood.MOSTLY)

            assertEquals(
                mapOf(day1 to CheckInMood.KEPT, day1.plusDays(1) to CheckInMood.MOSTLY),
                repo.observeAll().first(),
            )
            val one = repo.get(day1)!!
            assertEquals("good day", one.note)
            assertEquals(1_700_000_000_000L, one.checkedInAt)
            assertNull(repo.get(day1.plusDays(9)))
        }

    @Test
    fun unlockEvents() =
        runBlocking {
            val repo = RoomUnlockRepository(db.unlockDao())
            assertNull(repo.observeUnlockedUntil().first())
            assertEquals(0, repo.observeUnlockCount().first())

            repo.startUnlock(1_000, 2_000, UnlockSource.KEY)
            repo.startUnlock(5_000, 5_500, UnlockSource.EMERGENCY)
            assertEquals(5_500L, repo.observeUnlockedUntil().first())
            assertEquals(2, repo.observeUnlockCount().first())
        }

    @Test
    fun endUnlockClosesTheLatestWindow() =
        runBlocking {
            val repo = RoomUnlockRepository(db.unlockDao())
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
    fun emergencyRequest() =
        runBlocking {
            val repo = RoomUnlockRepository(db.unlockDao())
            assertNull(repo.observeEmergency().first())

            repo.requestEmergency(requestedAtMs = 100, requestedElapsedRealtimeMs = 50, requestedBootCount = 4, readyAtMs = 900)
            assertEquals(EmergencyRequest(100, 50, 4, 900, null, null), repo.observeEmergency().first())

            repo.cancelEmergency(200)
            assertEquals(200L, repo.observeEmergency().first()?.cancelledAtMs)

            repo.requestEmergency(300, 150, 4, 1_000)
            repo.consumeEmergency(1_100)
            val consumed = repo.observeEmergency().first()!!
            assertEquals(1_100L, consumed.consumedAtMs)
            assertNull(consumed.cancelledAtMs)

            // A new request cancels one that is still open.
            repo.requestEmergency(400, 250, 4, 1_200)
            repo.requestEmergency(500, 350, 4, 1_300)
            val latest = repo.observeEmergency().first()!!
            assertEquals(500L, latest.requestedAtMs)
            assertTrue(latest.isOpen)
        }
}
