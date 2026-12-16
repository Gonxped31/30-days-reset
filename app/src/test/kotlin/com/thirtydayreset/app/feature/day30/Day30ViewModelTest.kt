package com.thirtydayreset.app.feature.day30

import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.LetterKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private class DayClock(
    var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}

@OptIn(ExperimentalCoroutinesApi::class)
class Day30ViewModelTest {
    private val start = LocalDate.parse("2027-01-02")
    private val reset = FakeResetRepository()
    private val letters = FakeLetterRepository()
    private val checkIns = FakeCheckInRepository()
    private val clock = DayClock(Instant.parse("2027-01-31T12:00:00Z"))
    private val body = "Dear me. This is private."

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun seed() {
        reset.startPlan(start, 15)
        letters.save(LetterKind.DAY1, body, start.plusDays(29), listOf("a line"))
    }

    private fun TestScope.viewModel(): Day30ViewModel {
        val vm = Day30ViewModel(reset, letters, checkIns, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    @Test
    fun `before the letter's date the flow is unavailable`() =
        runTest {
            seed()
            clock.now = Instant.parse("2027-01-30T12:00:00Z")
            assertEquals(Day30UiState.Unavailable, viewModel().state.value)
        }

    @Test
    fun `on its date the arrival step shows no letter text`() =
        runTest {
            seed()
            val state = assertIs<Day30UiState.Content>(viewModel().state.value)
            assertEquals(Day30Step.ARRIVAL, state.step)
            assertNull(state.body)
            assertFalse(state.toString().contains("private"))
        }

    @Test
    fun `opening the letter reveals the body and records the first open`() =
        runTest {
            seed()
            val vm = viewModel()
            vm.openLetter()
            val state = assertIs<Day30UiState.Content>(vm.state.value)
            assertEquals(Day30Step.LETTER, state.step)
            assertEquals(body, state.body)
            assertNotNull(letters.get(LetterKind.DAY1)?.openedAt)
        }

    @Test
    fun `days kept come from the check-ins`() =
        runTest {
            seed()
            repeat(5) { checkIns.checkIn(start.plusDays(it.toLong()), com.thirtydayreset.core.data.CheckInMood.KEPT) }
            assertEquals(5, assertIs<Day30UiState.Content>(viewModel().state.value).daysKept)
        }
}
