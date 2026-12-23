package com.thirtydayreset.app.feature.emergency

import com.thirtydayreset.app.feature.block.MainDispatcherRule
import com.thirtydayreset.app.feature.block.MutableClock
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.FakeUnlockRepository
import com.thirtydayreset.core.data.KeyKind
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EmergencyViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val minute = 60_000L
    private val hour = 60 * minute
    private val now = Instant.parse("2027-01-11T20:00:00Z").toEpochMilli()
    private val start = LocalDate.parse("2027-01-02") // 2027-01-11 is day 10

    private val clock = MutableClock(now)
    private var elapsed = 5_000_000L
    private var boots = 7
    private val reset = FakeResetRepository()
    private val keys = FakeKeyRepository()
    private val checkIns = FakeCheckInRepository()
    private val unlocks = FakeUnlockRepository()
    private val effects = mutableListOf<EmergencyEffect>()

    private val access = MutableStateFlow(true)

    private fun viewModel() =
        EmergencyViewModel(
            unlocks = unlocks,
            reset = reset,
            keys = keys,
            checkIns = checkIns,
            clock = clock,
            elapsed = ElapsedRealtimeSource { elapsed },
            bootCount = BootCountSource { boots },
            access = access,
        )

    private suspend fun seed(unlockMinutes: Int = 15) {
        reset.startPlan(start, unlockMinutes)
        keys.pair(KeyKind.NFC_TAG, "abc123")
        keys.setLocationLabel("kitchen drawer")
        checkIns.checkIn(start, CheckInMood.KEPT)
    }

    private fun TestScope.collecting(vm: EmergencyViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }
    }

    private fun TestScope.passTime(ms: Long) {
        clock.millis += ms
        elapsed += ms
        advanceTimeBy(1_100)
    }

    @Test
    fun `without a request EM-01 offers the wait and shows the unlock length`() =
        runTest {
            seed(unlockMinutes = 30)
            val vm = viewModel()
            collecting(vm)
            assertEquals(EmergencyUiState.Intro(unlockMinutes = 30), vm.state.value)
        }

    @Test
    fun `starting the wait stores the clocks and a ready time 24 hours out`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)

            vm.onEvent(EmergencyEvent.StartWait)

            val request = assertNotNull(unlocks.observeEmergency().first())
            assertEquals(now, request.requestedAtMs)
            assertEquals(elapsed, request.requestedElapsedRealtimeMs)
            assertEquals(boots, request.requestedBootCount)
            assertEquals(now + CoolingOff.WAIT_MS, request.readyAtMs)
            assertTrue(request.isOpen)

            val waiting = assertIs<EmergencyUiState.Waiting>(vm.state.value)
            assertEquals(24, waiting.remainingHours)
            assertEquals(0, waiting.remainingMinutes)
            assertEquals(now + CoolingOff.WAIT_MS, waiting.readyAtMs)
            assertEquals(10, waiting.day)
            assertEquals("kitchen drawer", waiting.location)
            assertEquals(15, waiting.unlockMinutes)
            assertEquals(false, waiting.keptBlocking)

            reset.markKeptBlocking() // no day left to mention
            assertEquals(true, (vm.state.value as EmergencyUiState.Waiting).keptBlocking)
        }

    @Test
    fun `a second tap on start does not restart the wait`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(2 * hour)

            vm.onEvent(EmergencyEvent.StartWait)

            assertEquals(now, unlocks.observeEmergency().first()?.requestedAtMs)
            assertEquals(22, assertIs<EmergencyUiState.Waiting>(vm.state.value).remainingHours)
        }

    @Test
    fun `the wait counts down and becomes ready after 24 hours`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)

            passTime(23 * hour + 30 * minute)
            val waiting = assertIs<EmergencyUiState.Waiting>(vm.state.value)
            assertEquals(0, waiting.remainingHours)
            assertEquals(30, waiting.remainingMinutes)

            passTime(30 * minute)
            assertEquals(EmergencyUiState.Ready(unlockMinutes = 15), vm.state.value)
        }

    @Test
    fun `changing the phone clock does not shorten the wait`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)

            clock.millis += 30 * hour // clock moved forward, the monotonic clock did not
            elapsed += hour
            advanceTimeBy(1_100)

            val waiting = assertIs<EmergencyUiState.Waiting>(vm.state.value)
            assertEquals(23, waiting.remainingHours)
        }

    @Test
    fun `a reboot falls back to the wall clock`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)

            boots += 1
            elapsed = 1_000L // monotonic clock restarted
            clock.millis += 25 * hour
            advanceTimeBy(1_100)

            assertIs<EmergencyUiState.Ready>(vm.state.value)
        }

    @Test
    fun `unlocking when ready opens one window, uses the request and reports it`() =
        runTest {
            seed(unlockMinutes = 5)
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(25 * hour)
            val unlockAt = clock.millis

            vm.onEvent(EmergencyEvent.UnlockNow)

            assertEquals(unlockAt + 5 * minute, unlocks.observeUnlockedUntil().first())
            assertEquals(1, unlocks.observeUnlockCount().first())
            assertEquals(unlockAt, unlocks.observeEmergency().first()?.consumedAtMs)
            assertEquals(listOf<EmergencyEffect>(EmergencyEffect.Unlocked(unlockAt, unlockAt + 5 * minute)), effects)
        }

    @Test
    fun `a used unlock needs a new 24 hour wait`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(25 * hour)
            vm.onEvent(EmergencyEvent.UnlockNow)
            assertIs<EmergencyUiState.Intro>(vm.state.value)

            vm.onEvent(EmergencyEvent.UnlockNow) // a second tap does nothing
            assertEquals(1, unlocks.observeUnlockCount().first())

            vm.onEvent(EmergencyEvent.StartWait)
            val waiting = assertIs<EmergencyUiState.Waiting>(vm.state.value)
            assertEquals(24, waiting.remainingHours)
            assertEquals(0, waiting.remainingMinutes)
        }

    @Test
    fun `unlocking before the wait is over does nothing and closes`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(5 * hour)

            vm.onEvent(EmergencyEvent.UnlockNow)

            assertNull(unlocks.observeUnlockedUntil().first())
            assertTrue(unlocks.observeEmergency().first()?.isOpen == true)
            assertEquals(listOf<EmergencyEffect>(EmergencyEffect.Dismissed), effects)
        }

    @Test
    fun `saving it for later keeps the unlock ready with no new wait`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(24 * hour)
            assertIs<EmergencyUiState.Ready>(vm.state.value)

            vm.onEvent(EmergencyEvent.Dismiss)
            assertEquals(listOf<EmergencyEffect>(EmergencyEffect.Dismissed), effects)

            passTime(10 * hour)
            assertIs<EmergencyUiState.Ready>(vm.state.value)
            assertTrue(unlocks.observeEmergency().first()?.isOpen == true)

            val later = clock.millis
            vm.onEvent(EmergencyEvent.UnlockNow)
            assertEquals(later + 15 * minute, unlocks.observeUnlockedUntil().first())
        }

    @Test
    fun `cancelling ends the request without unlocking and a new request waits again`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(3 * hour)

            vm.onEvent(EmergencyEvent.CancelRequest)

            assertEquals(listOf<EmergencyEffect>(EmergencyEffect.Cancelled), effects)
            assertEquals(clock.millis, unlocks.observeEmergency().first()?.cancelledAtMs)
            assertNull(unlocks.observeUnlockedUntil().first())
            assertIs<EmergencyUiState.Intro>(vm.state.value)

            vm.onEvent(EmergencyEvent.StartWait)
            assertEquals(24, assertIs<EmergencyUiState.Waiting>(vm.state.value).remainingHours)
        }

    @Test
    fun `without a location EM-02 has none to show`() =
        runTest {
            reset.startPlan(start, 15)
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            assertNull(assertIs<EmergencyUiState.Waiting>(vm.state.value).location)
        }

    @Test
    fun `without access a ready unlock opens no window and stays ready`() =
        runTest {
            seed()
            val vm = viewModel()
            collecting(vm)
            vm.onEvent(EmergencyEvent.StartWait)
            passTime(25 * hour)
            access.value = false

            vm.onEvent(EmergencyEvent.UnlockNow)

            assertNull(unlocks.observeUnlockedUntil().first())
            assertEquals(0, unlocks.observeUnlockCount().first())
            assertNull(unlocks.observeEmergency().first()?.consumedAtMs)
            assertEquals(listOf<EmergencyEffect>(EmergencyEffect.Dismissed), effects)
        }
}
