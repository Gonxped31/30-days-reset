package com.thirtydayreset.app.feature.day30

import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.ResetStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class NextViewModelTest {
    private val start = LocalDate.parse("2027-01-02")
    private val reset = FakeResetRepository()
    private val checkIns = FakeCheckInRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Day 31 unless [now] says otherwise. */
    private fun TestScope.viewModel(
        now: String = "2027-02-01T12:00:00Z",
        access: Boolean = true,
    ): NextViewModel {
        val vm = NextViewModel(reset, checkIns, Clock.fixed(Instant.parse(now), ZoneOffset.UTC), flowOf(access))
        vm.state.launchIn(backgroundScope)
        testScheduler.runCurrent()
        return vm
    }

    private suspend fun start() = reset.startPlan(start, unlockMinutes = 15)

    @Test
    fun `it opens on a finished reset and changes nothing by itself`() =
        runTest {
            start()
            checkIns.checkIn(start, CheckInMood.KEPT)
            assertEquals(NextUiState.Content(daysKept = 1, lengthDays = 30), viewModel().state.value)
            assertEquals(ResetStatus.ACTIVE, reset.getPlan()?.status)
        }

    @Test
    fun `keeping blocking is not offered without access`() =
        runTest {
            start()
            val state = viewModel(access = false).state.value
            assertEquals(NextUiState.Content(0, 30, listOf(NextChoice.NEW_RESET, NextChoice.BREAK)), state)
        }

    @Test
    fun `it closes without a finished reset`() =
        runTest {
            assertEquals(NextUiState.Closed, viewModel().state.value)
            start()
            assertEquals(NextUiState.Closed, viewModel(now = "2027-01-31T12:00:00Z").state.value)
            reset.markEnded(atMs = 5)
            assertEquals(NextUiState.Closed, viewModel().state.value)
        }

    @Test
    fun `it closes when the reset is ended underneath`() =
        runTest {
            start()
            val vm = viewModel()
            reset.markEnded(atMs = 5)
            testScheduler.runCurrent()
            assertEquals(NextUiState.Closed, vm.state.value)
        }

    @Test
    fun `each choice is saved and closes the screen`() =
        runTest {
            start()
            for ((choice, status) in listOf(
                NextChoice.BREAK to ResetStatus.COMPLETED,
                NextChoice.KEEP_BLOCKING to ResetStatus.KEPT_BLOCKING,
            )) {
                val vm = viewModel()
                vm.choose(choice)
                testScheduler.runCurrent()
                assertEquals(status, reset.getPlan()?.status)
                assertEquals(NextUiState.Closed, vm.state.value)
            }
        }

    @Test
    fun `keeping blocking cancels a wait to end the reset`() =
        runTest {
            start()
            reset.requestEnd(requestedAtMs = 1, requestedElapsedRealtimeMs = 1, requestedBootCount = 1)
            viewModel().choose(NextChoice.KEEP_BLOCKING)
            testScheduler.runCurrent()
            assertNull(reset.observeEndRequest().first())
        }

    @Test
    fun `it offers no way around the wait while blocking is kept`() =
        runTest {
            start()
            reset.markKeptBlocking()
            assertEquals(NextUiState.Closed, viewModel().state.value)
        }
}
