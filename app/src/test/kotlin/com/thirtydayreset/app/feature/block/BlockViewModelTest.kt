package com.thirtydayreset.app.feature.block

import com.thirtydayreset.app.feature.emergency.BootCountSource
import com.thirtydayreset.app.feature.emergency.ElapsedRealtimeSource
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.FakeUnlockRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.UnlockSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BlockViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val minute = 60_000L
    private val now = Instant.parse("2027-01-11T20:00:00Z").toEpochMilli()
    private val start = LocalDate.parse("2027-01-02") // 2027-01-11 is day 10

    private val clock = MutableClock(now)
    private var elapsed = 1_000_000L
    private var boots = 7
    private val reset = FakeResetRepository()
    private val keys = FakeKeyRepository()
    private val letters = FakeLetterRepository()
    private val checkIns = FakeCheckInRepository()
    private val apps = FakeBlockedAppRepository()
    private val unlocks = FakeUnlockRepository()
    private val tracker = RepeatedOpenTracker()

    private val access = MutableStateFlow(true)

    private fun viewModel() =
        BlockViewModel(
            reset = reset,
            keys = keys,
            letters = letters,
            checkIns = checkIns,
            blockedApps = apps,
            unlocks = unlocks,
            clock = clock,
            elapsed = ElapsedRealtimeSource { elapsed },
            bootCount = BootCountSource { boots },
            openTracker = tracker,
            random = Random(1),
            access = access,
        )

    private suspend fun seed(
        lines: List<String> = listOf("I want my evenings back.", "Read more, scroll less."),
        unlockMinutes: Int = 15,
    ) {
        reset.startPlan(start, unlockMinutes)
        keys.pair(KeyKind.NFC_TAG, "abc123")
        keys.setLocationLabel("kitchen drawer")
        letters.save(LetterKind.DAY1, body = "SECRET LETTER BODY", unlockOn = start.plusDays(30), blockScreenLines = lines)
        apps.add("com.example.scroll", "Scrollgram")
        // Nine days checked in: days 1..9 kept except day 4 missed.
        (0..8).forEach { checkIns.checkIn(start.plusDays(it.toLong()), if (it == 3) CheckInMood.MISSED else CheckInMood.KEPT) }
    }

    private fun TestScope.collecting(vm: BlockViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
    }

    private fun BlockViewModel.locked() = assertIs<BlockUiState.Locked>(state.value)

    @Test
    fun `the block screen shows the day, days kept, location and one line`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            val locked = vm.locked()
            assertEquals("Scrollgram", locked.appLabel)
            assertEquals(10, locked.day)
            assertEquals(8, locked.daysKept)
            assertEquals("kitchen drawer", locked.location)
            assertEquals(KeyKind.NFC_TAG, locked.keyKind)
            assertTrue(locked.line in listOf("I want my evenings back.", "Read more, scroll less."))
            assertNull(locked.emergencyWait)
            assertFalse(locked.keptBlocking)

            reset.markKeptBlocking() // no day left to count
            assertTrue(vm.locked().keptBlocking)
        }

    @Test
    fun `the letter body is never shown`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            repeat(10) {
                vm.onLaunched("com.example.scroll")
                assertFalse(
                    vm
                        .locked()
                        .line
                        .orEmpty()
                        .contains("SECRET"),
                )
            }
        }

    @Test
    fun `no chosen lines means no quote`() =
        runTest {
            seed(lines = emptyList())
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            assertNull(vm.locked().line)
        }

    @Test
    fun `an app that is not in the blocked list has no label`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.other")
            assertNull(vm.locked().appLabel)
        }

    @Test
    fun `the matching key starts an unlock window of the planned length`() =
        runTest {
            seed(unlockMinutes = 30)
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            vm.onKeyRead("ABC123") // fingerprints compare case-insensitively

            assertEquals(now + 30 * minute, unlocks.observeUnlockedUntil().first())
            val unlocked = assertIs<BlockUiState.Unlocked>(vm.state.value)
            assertEquals(UnlockSource.KEY, unlocked.source)
            assertEquals(30, unlocked.durationMinutes)
            assertEquals(30 * minute, unlocked.remainingMs)
            assertEquals("Scrollgram", unlocked.openAppLabel)
        }

    @Test
    fun `the countdown follows the clock and ends at zero`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onKeyRead("abc123")

            clock.millis = now + 4 * minute
            advanceTimeBy(1_100)
            assertEquals(11 * minute, assertIs<BlockUiState.Unlocked>(vm.state.value).remainingMs)

            clock.millis = now + 15 * minute
            advanceTimeBy(1_100)
            assertEquals(0L, assertIs<BlockUiState.Unlocked>(vm.state.value).remainingMs)

            clock.millis = now + 40 * minute
            advanceTimeBy(1_100)
            assertEquals(0L, assertIs<BlockUiState.Unlocked>(vm.state.value).remainingMs)
        }

    @Test
    fun `a wrong tag unlocks nothing and asks for a reject cue`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            vm.onKeyRead("someone-elses-tag")

            assertNull(unlocks.observeUnlockedUntil().first())
            val locked = vm.locked()
            assertTrue(locked.showWrongKey)
            assertEquals(1, locked.wrongKeyCount)

            vm.onKeyRead("another-wrong-tag")
            assertEquals(2, vm.locked().wrongKeyCount)
        }

    @Test
    fun `a wrong tag message clears when the screen is shown again`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onKeyRead("nope")
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.locked().showWrongKey)
        }

    @Test
    fun `a second block while unlocked or scanning shows BL-01 again with the new app`() =
        runTest {
            seed()
            apps.add("com.example.video", "Videos")
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onKeyRead("abc123")
            assertIs<BlockUiState.Unlocked>(vm.state.value)

            vm.onLaunched("com.example.video")

            assertEquals("Videos", vm.locked().appLabel)
        }

    @Test
    fun `a second read of the same tap does not start a second window`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onKeyRead("abc123")
            clock.millis = now + minute
            vm.onKeyRead("abc123")

            assertEquals(1, unlocks.observeUnlockCount().first())
            assertEquals(now + 15 * minute, unlocks.observeUnlockedUntil().first())
        }

    @Test
    fun `a QR key shows the scan card and BL-03 opens and closes`() =
        runTest {
            seed()
            keys.pair(KeyKind.QR_CODE, "qrfp")
            keys.setLocationLabel("bathroom door")
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            assertEquals(KeyKind.QR_CODE, vm.locked().keyKind)

            vm.onEvent(BlockEvent.ScanCode)
            val scan = assertIs<BlockUiState.QrScan>(vm.state.value)
            assertEquals("bathroom door", scan.location)
            assertFalse(scan.wrongCode)

            vm.onKeyRead("not-it")
            assertTrue(assertIs<BlockUiState.QrScan>(vm.state.value).wrongCode)
            assertNull(unlocks.observeUnlockedUntil().first())

            vm.onEvent(BlockEvent.ScanCode)
            assertFalse(assertIs<BlockUiState.QrScan>(vm.state.value).wrongCode)

            vm.onEvent(BlockEvent.CloseScan)
            vm.locked()

            vm.onEvent(BlockEvent.ScanCode)
            vm.onKeyRead("qrfp")
            assertIs<BlockUiState.Unlocked>(vm.state.value)
            assertEquals(now + 15 * minute, unlocks.observeUnlockedUntil().first())
        }

    @Test
    fun `the third block screen within ten minutes shows the back again card`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.locked().repeatedOpen)
            clock.millis = now + 2 * minute
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.locked().repeatedOpen)
            clock.millis = now + 5 * minute
            vm.onLaunched("com.example.scroll")
            assertTrue(vm.locked().repeatedOpen)
        }

    @Test
    fun `opening the emergency flow from Settings is not a block screen`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            repeat(3) { vm.onLaunched(null, emergencyOnly = true) }

            assertTrue(vm.host.value.emergencyOpen)
            assertTrue(vm.host.value.emergencyOnly)
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.locked().repeatedOpen)
            assertFalse(vm.host.value.emergencyOpen)
        }

    @Test
    fun `the relocked flag shows the times up chip`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll", relocked = true)
            assertTrue(vm.locked().timesUp)
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.locked().timesUp)
        }

    @Test
    fun `a running emergency wait replaces the entry label`() =
        runTest {
            seed()
            unlocks.requestEmergency(now - 1 * 60 * minute, elapsed - 1 * 60 * minute, boots, now - 60 * minute + CoolingOff.WAIT_MS)
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            val wait = assertNotNull(vm.locked().emergencyWait)
            assertEquals(23, wait.hours)
            assertEquals(0, wait.minutes)
        }

    @Test
    fun `the emergency entry opens the flow and an emergency unlock shows BL-02 for the emergency`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            vm.onEvent(BlockEvent.OpenEmergency)
            assertTrue(vm.host.value.emergencyOpen)

            vm.onEmergencyUnlocked(now, now + 15 * minute)

            assertFalse(vm.host.value.emergencyOpen)
            val unlocked = assertIs<BlockUiState.Unlocked>(vm.state.value)
            assertEquals(UnlockSource.EMERGENCY, unlocked.source)
            assertNull(unlocked.openAppLabel)
        }

    @Test
    fun `closing the emergency flow returns to BL-01`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onEvent(BlockEvent.OpenEmergency)
            vm.onEmergencyClosed()
            assertFalse(vm.host.value.emergencyOpen)
            vm.locked()
        }

    @Test
    fun `NFC being off is reported on the card`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")
            vm.onNfcStateChanged(false)
            assertFalse(vm.locked().nfcOn)
            vm.onNfcStateChanged(true)
            assertTrue(vm.locked().nfcOn)
        }

    @Test
    fun `without access the right key opens no window`() =
        runTest {
            seed()
            access.value = false
            val vm = viewModel()
            collecting(vm)
            vm.onLaunched("com.example.scroll")

            vm.onKeyRead("abc123") // a sticker tap
            vm.onEvent(BlockEvent.ScanCode)
            vm.onKeyRead("abc123") // a QR scan

            assertNull(unlocks.observeUnlockedUntil().first())
            assertEquals(0, unlocks.observeUnlockCount().first())
        }

    @Test
    fun `the block screen closes when access ends while it is up`() =
        runTest {
            seed()
            val vm = viewModel()
            vm.onLaunched("com.example.scroll")
            assertFalse(vm.closeForPause.value)

            access.value = false
            assertTrue(vm.closeForPause.value)
            vm.onEvent(BlockEvent.OpenEmergency)
            assertTrue(vm.closeForPause.value)
        }

    @Test
    fun `the emergency flow from Settings is not closed for a pause`() =
        runTest {
            access.value = false
            val vm = viewModel()
            vm.onLaunched(blockedPackage = null, emergencyOnly = true)
            assertFalse(vm.closeForPause.value)
        }
}
