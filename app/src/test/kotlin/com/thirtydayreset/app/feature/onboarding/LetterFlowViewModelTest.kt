package com.thirtydayreset.app.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import com.thirtydayreset.app.feature.onboarding.letter.LetterFlowViewModel
import com.thirtydayreset.app.feature.onboarding.letter.SealUiState
import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LetterFlowViewModelTest {
    // 2027-01-02, 20:00 UTC: after the 4 a.m. boundary, so the program day is the 2nd.
    private val clock = Clock.fixed(Instant.parse("2027-01-02T20:00:00Z"), ZoneOffset.UTC)
    private val start = LocalDate.parse("2027-01-02")
    private val reset = FakeResetRepository()
    private val letters = FakeLetterRepository()
    private val savedState = SavedStateHandle()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private var transactions = 0

    private fun viewModel(
        repository: LetterRepository = letters,
        state: SavedStateHandle = savedState,
        daysLater: Long = 0,
    ) = LetterFlowViewModel(state, reset, repository, Clock.offset(clock, Duration.ofDays(daysLater)), {
        ZoneOffset.UTC
    }, { date -> "Dear me in ${date.month}," }) { block ->
        transactions++
        block()
    }

    /** A first reset, 40 days old, with its letter. */
    private suspend fun finishedReset() {
        letters.save(LetterKind.DAY1, "first", start.minusDays(11), listOf("a"))
        reset.startPlan(start.minusDays(40), unlockMinutes = 30)
    }

    private val story = "Dear me in JANUARY,\n\nI want my evenings back. I keep reaching for my phone."

    @Test
    fun `the letter starts with the greeting for the month it opens in`() {
        val vm = viewModel()
        assertEquals("Dear me in JANUARY,\n\n", vm.writeState.value.body)
        assertEquals(start, vm.writeState.value.today)
        assertEquals(start.plusDays(29), vm.writeState.value.unlockOn)
        assertFalse(vm.writeState.value.canContinue)
    }

    @Test
    fun `next is allowed from forty characters and not over the limit`() {
        val vm = viewModel()
        vm.onBodyChange("x".repeat(40))
        assertTrue(vm.writeState.value.canContinue)
        vm.onBodyChange("x".repeat(2001))
        assertTrue(vm.writeState.value.overLimit)
        assertFalse(vm.writeState.value.canContinue)
    }

    @Test
    fun `the draft survives a new view model with the same saved state`() {
        viewModel().onBodyChange(story)
        assertEquals(story, viewModel().writeState.value.body)
    }

    @Test
    fun `lines come from the letter without the greeting and the first one is picked`() {
        val vm = viewModel()
        vm.onBodyChange(story)
        val line = vm.lineState.value
        assertEquals(listOf("I want my evenings back.", "I keep reaching for my phone."), line.options.map { it.full })
        assertEquals(0, line.selectedIndex)
        assertEquals("I want my evenings back.", line.chosenLine)
        vm.onSelectLine(1)
        assertEquals("I keep reaching for my phone.", vm.lineState.value.chosenLine)
    }

    @Test
    fun `a custom line replaces the picked sentence and is limited to 120 characters`() {
        val vm = viewModel()
        vm.onBodyChange(story)
        vm.onCustomLineChange("y".repeat(200))
        val line = vm.lineState.value
        assertNull(line.selectedIndex)
        assertEquals(120, line.chosenLine?.length)
        vm.onSelectLine(0)
        assertEquals("I want my evenings back.", vm.lineState.value.chosenLine)
    }

    @Test
    fun `a letter with no sentences opens the custom field`() {
        val vm = viewModel()
        vm.onBodyChange("...")
        assertTrue(vm.lineState.value.customOpen)
        assertFalse(vm.lineState.value.canUse)
        vm.onCustomLineChange("Tonight is mine.")
        assertTrue(vm.lineState.value.canUse)
    }

    @Test
    fun `editing a long sentence moves a shortened copy into the custom field`() {
        val vm = viewModel()
        vm.onBodyChange("Dear me in JANUARY,\n\n" + "word ".repeat(60).trim() + ".")
        assertTrue(
            vm.lineState.value.options
                .single()
                .isTrimmed,
        )
        vm.onEditLongLine(0)
        assertTrue(vm.lineState.value.customOpen)
        assertTrue(vm.lineState.value.customText.length <= 120)
        assertTrue(
            vm.lineState.value.customText
                .isNotBlank(),
        )
    }

    @Test
    fun `sealing saves the letter with the chosen line and starts the plan`() =
        runTest {
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.onSelectLine(1)

            vm.seal()

            val letter = letters.get(LetterKind.DAY1)!!
            assertEquals(story, letter.body)
            assertEquals(start.plusDays(29), letter.unlockOn)
            assertEquals(listOf("I keep reaching for my phone."), letter.blockScreenLines)
            val plan = reset.getPlan()!!
            assertEquals(start, plan.startDate)
            assertEquals(UnlockWindow.DEFAULT_MINUTES, plan.unlockMinutes)
            assertEquals(ResetStatus.ACTIVE, plan.status)
            assertEquals(SealUiState.Sealed(start.plusDays(29)), vm.sealState.value)
        }

    @Test
    fun `a new reset's letter leaves earlier ones untouched, sealed or opened`() =
        runTest {
            letters.save(LetterKind.DAY1, "opened one", start.minusDays(40), listOf("a"))
            letters.markOpened(LetterKind.DAY1, 100)
            letters.save(LetterKind.DAY1, "sealed one", start.plusDays(5), listOf("b"))
            reset.startPlan(start.minusDays(24), unlockMinutes = 15)
            val earlier = letters.observeAll().first()

            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()

            val all = letters.observeAll().first()
            assertEquals(story, all.first().body)
            assertEquals(earlier, all.drop(1))
            assertEquals(2, earlier.size)
        }

    @Test
    fun `sealing again in the same setup rewrites the one letter`() =
        runTest {
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            vm.onBodyChange("$story More.")
            vm.seal()
            assertEquals(listOf("$story More."), letters.observeAll().first().map { it.body })
        }

    @Test
    fun `a setup that never started the plan leaves no second letter`() =
        runTest {
            letters.save(LetterKind.DAY1, "left behind", start.plusDays(29), listOf("a"))
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            vm.onBodyChange("$story More.")
            vm.seal()
            assertEquals(listOf("$story More."), letters.observeAll().first().map { it.body })
        }

    @Test
    fun `a sealed screen restored days later changes neither the letter nor the reset`() =
        runTest {
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            val sealed = letters.observeAll().first()
            val plan = reset.getPlan()

            for (days in listOf(1L, 29L, 30L, 45L)) {
                val restored = viewModel(daysLater = days)
                restored.seal()
                assertEquals(sealed, letters.observeAll().first(), "after $days days")
                assertEquals(plan, reset.getPlan(), "after $days days")
                assertEquals(SealUiState.Sealed(start.plusDays(29)), restored.sealState.value)
            }
        }

    @Test
    fun `an edit made the next day keeps the opening date`() =
        runTest {
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            val restored = viewModel(daysLater = 1)
            restored.onBodyChange("$story More.")
            restored.seal()
            val letter = letters.observeAll().first().single()
            assertEquals("$story More.", letter.body)
            assertEquals(start.plusDays(29), letter.unlockOn)
        }

    @Test
    fun `sealing keeps a plan that already exists`() =
        runTest {
            val earlier = LocalDate.parse("2026-12-20")
            reset.startPlan(earlier, unlockMinutes = 30)
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            assertEquals(earlier, reset.getPlan()!!.startDate)
            assertEquals(30, reset.getPlan()!!.unlockMinutes)
            assertEquals(earlier.plusDays(29), letters.get(LetterKind.DAY1)!!.unlockOn)
        }

    @Test
    fun `sealing again with nothing changed does not save twice`() =
        runTest {
            val counting = CountingLetters()
            val vm = viewModel(counting)
            vm.onBodyChange(story)
            vm.seal()
            vm.seal()
            assertEquals(1, counting.saves)
            vm.onBodyChange("$story More.")
            vm.seal()
            assertEquals(2, counting.saves)
        }

    @Test
    fun `a new reset starts after a finished, kept, rested or ended one and keeps its unlock length`() =
        runTest {
            val before =
                listOf<suspend () -> Unit>({}, { reset.markKeptBlocking() }, { reset.markCompleted(5) }, { reset.markEnded(5) })
            for (leaveFirst in before) {
                finishedReset()
                leaveFirst()
                val vm = viewModel(state = SavedStateHandle())
                vm.onBodyChange(story)
                vm.seal()
                val plan = reset.getPlan()!!
                assertEquals(start, plan.startDate)
                assertEquals(30, plan.unlockMinutes)
                assertEquals(ResetStatus.ACTIVE, plan.status)
                assertEquals(
                    listOf(story, "first"),
                    letters
                        .observeAll()
                        .first()
                        .take(2)
                        .map { it.body },
                )
            }
        }

    @Test
    fun `writing a new letter without sealing it changes nothing`() =
        runTest {
            finishedReset()
            val plan = reset.getPlan()
            viewModel().onBodyChange(story)
            assertEquals(plan, reset.getPlan())
            assertEquals(listOf("first"), letters.observeAll().first().map { it.body })
        }

    @Test
    fun `sealing twice in a new reset makes one letter and one plan, saved in one transaction`() =
        runTest {
            finishedReset()
            val vm = viewModel()
            vm.onBodyChange(story)
            vm.seal()
            assertEquals(1, transactions)
            vm.onBodyChange("$story More.")
            vm.seal()
            assertEquals(listOf("$story More.", "first"), letters.observeAll().first().map { it.body })
            assertEquals(start, reset.getPlan()!!.startDate)
        }

    @Test
    fun `sealing again after the saved letter id was lost makes no second letter`() =
        runTest {
            finishedReset()
            viewModel().apply { onBodyChange(story) }.seal()
            val restored = SavedStateHandle(mapOf("body" to story))
            viewModel(state = restored).seal()
            assertEquals(listOf(story, "first"), letters.observeAll().first().map { it.body })
        }

    @Test
    fun `sealing without a line fails and saves nothing`() =
        runTest {
            val vm = viewModel()
            vm.onBodyChange("...")
            vm.seal()
            assertIs<SealUiState.Failed>(vm.sealState.value)
            assertNull(letters.get(LetterKind.DAY1))
            assertNull(reset.getPlan())
        }

    @Test
    fun `a failing save shows the failed state and can be retried`() =
        runTest {
            val failing = CountingLetters(failures = 1)
            val vm = viewModel(failing)
            vm.onBodyChange(story)
            vm.seal()
            assertIs<SealUiState.Failed>(vm.sealState.value)
            assertNull(reset.getPlan())
            vm.seal()
            assertIs<SealUiState.Sealed>(vm.sealState.value)
            assertEquals(1, failing.saves)
        }

    /** Wraps the in-memory fake to count saves and fail the first ones. */
    private class CountingLetters(
        private var failures: Int = 0,
        private val inner: FakeLetterRepository = FakeLetterRepository(),
    ) : LetterRepository by inner {
        var saves = 0

        override suspend fun save(
            kind: LetterKind,
            body: String,
            unlockOn: LocalDate,
            blockScreenLines: List<String>,
        ): Long {
            count()
            return inner.save(kind, body, unlockOn, blockScreenLines)
        }

        override suspend fun rewrite(
            id: Long,
            body: String,
            unlockOn: LocalDate,
            blockScreenLines: List<String>,
        ) {
            count()
            inner.rewrite(id, body, unlockOn, blockScreenLines)
        }

        private fun count() {
            if (failures > 0) {
                failures--
                error("disk full")
            }
            saves++
        }
    }
}
