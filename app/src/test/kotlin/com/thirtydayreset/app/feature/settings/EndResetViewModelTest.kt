package com.thirtydayreset.app.feature.settings

import app.cash.turbine.test
import com.thirtydayreset.core.data.CoolingOff
import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.LetterKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import com.thirtydayreset.app.R.string as S

class EndResetViewModelTest : MainDispatcherTest() {
    private val reset = FakeResetRepository()
    private val letters = FakeLetterRepository()
    private val clock = FakeSettingsClock(now = Instant.parse("2027-01-10T12:00:00Z").toEpochMilli())
    private val ticker = ManualTicker()
    private val access = MutableStateFlow(true)

    private suspend fun viewModel(): EndResetViewModel {
        reset.startPlan(LocalDate.of(2027, 1, 2), unlockMinutes = 15)
        return EndResetViewModel(reset, letters, clock, ticker.ticks, ZoneOffset.UTC, access)
    }

    @Test
    fun `before asking it shows the confirm screen with the date the letter opens`() =
        runTest {
            letters.save(LetterKind.DAY1, "body", LocalDate.of(2027, 2, 1), emptyList())
            val vm = viewModel()
            keepActive(vm.state)
            assertEquals(EndResetUiState.Confirm(LocalDate.of(2027, 2, 1)), vm.state.value)
        }

    @Test
    fun `without access the confirm screen says blocking is already off`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            access.value = false
            assertEquals(EndResetUiState.Confirm(null, blockingOff = true), vm.state.value)
        }

    @Test
    fun `starting records the wait with the raw clock fields`() =
        runTest {
            val vm = viewModel()
            vm.onStart()
            val request = assertNotNull(reset.observeEndRequest().first())
            assertEquals(clock.now, request.requestedAtMs)
            assertEquals(clock.elapsed, request.requestedElapsedRealtimeMs)
            assertEquals(clock.boot, request.requestedBootCount)
        }

    @Test
    fun `waiting shows the time left and the day to carry on from`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            val startedAt = clock.now
            vm.onStart()
            clock.advance(5 * 3_600_000L + 30 * 60_000L) // 5 h 30 min later
            ticker.tick()
            val waiting = assertIs<EndResetUiState.Waiting>(vm.state.value)
            assertEquals(WaitRemaining(18, 30), waiting.remaining)
            assertEquals(9, waiting.day) // 2027-01-02 is day 1
            assertEquals(startedAt + CoolingOff.WAIT_MS, waiting.endsAtMs)
        }

    @Test
    fun `changing the phone clock forward does not shorten the wait`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            vm.onStart()
            clock.now += 20 * 3_600_000L // wall clock jumps, monotonic clock does not
            ticker.tick()
            val waiting = assertIs<EndResetUiState.Waiting>(vm.state.value)
            assertEquals(WaitRemaining(24, 0), waiting.remaining)
        }

    @Test
    fun `cancelling clears the request and says so`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)
            vm.onStart()
            vm.effects.test {
                vm.onCancel()
                assertEquals(EndResetEffect.Cancelled, awaitItem())
            }
            assertNull(reset.observeEndRequest().first())
            assertIs<EndResetUiState.Confirm>(vm.state.value)
        }

    @Test
    fun `each state gets its own ST-11 texts`() =
        runTest {
            val vm = viewModel()
            keepActive(vm.state)

            suspend fun texts(): List<Int> {
                val confirm = assertIs<EndResetUiState.Confirm>(vm.state.value)
                vm.onStart()
                val wait = assertIs<EndResetUiState.Waiting>(vm.state.value)
                reset.cancelEnd()
                return listOf(confirm.body, wait.label, wait.body, wait.changedBody)
            }

            assertEquals(listOf(S.st11_body, S.st11_waiting_label, S.st11_waiting_body, S.st11_changed_body), texts())
            access.value = false
            assertEquals(listOf(S.st11_body_off, S.st11_waiting_label, S.st11_waiting_body_off, S.st11_changed_body), texts())
            reset.markKeptBlocking()
            assertEquals(listOf(S.st11_body_off_kept, S.st11_waiting_label, S.st11_waiting_body_off, S.st11_changed_body_kept_off), texts())
            access.value = true
            assertEquals(listOf(S.st11_body_kept, S.st11_waiting_label_kept, S.st11_waiting_body, S.st11_changed_body_kept), texts())
        }

    @Test
    fun `from its date the letter is no longer called sealed`() =
        runTest {
            letters.save(LetterKind.DAY1, "body", LocalDate.of(2027, 1, 11), emptyList())
            val vm = viewModel() // 2027-01-10
            keepActive(vm.state)
            assertEquals(false, (vm.state.value as EndResetUiState.Confirm).letterOpen)

            clock.advance(24 * 3_600_000L)
            ticker.tick()
            assertEquals(true, (vm.state.value as EndResetUiState.Confirm).letterOpen)
        }
}
