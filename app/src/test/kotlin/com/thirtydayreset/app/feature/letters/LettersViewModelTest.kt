package com.thirtydayreset.app.feature.letters

import com.thirtydayreset.core.data.FakeLetterRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.LetterKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class TestClock(
    var now: Instant,
) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}

@OptIn(ExperimentalCoroutinesApi::class)
class LettersViewModelTest {
    private val start = LocalDate.parse("2027-01-02")
    private val opensOn = start.plusDays(29)
    private val body = "Dear me. This body must stay sealed.\nSecond line.\n\nThird line.\nFourth line."

    private val reset = FakeResetRepository()
    private val letters = FakeLetterRepository()
    private val clock = TestClock(Instant.parse("2027-01-10T12:00:00Z"))
    private var blockingOn = true
    private val access = MutableStateFlow(true)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): LettersViewModel {
        val vm = LettersViewModel(reset, letters, { blockingOn }, clock, ticks = emptyFlow(), access = access)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    private fun LettersViewModel.content(): LettersUiState.Content = assertIs<LettersUiState.Content>(state.value)

    private suspend fun writeLetter() = letters.save(LetterKind.DAY1, body, opensOn, listOf("old line", "other"))

    @Test
    fun `the permission banner stays away in letters-only mode and the letter is unaffected`() =
        runTest {
            reset.startPlan(start, 15)
            writeLetter()
            blockingOn = false
            val vm = viewModel()
            assertTrue(vm.content().blockingPaused)
            val letter = vm.content().letter
            access.value = false
            assertFalse(vm.content().blockingPaused)
            assertEquals(letter, vm.content().letter)
        }

    @Test
    fun `before the date the letter is sealed and the state holds no text`() =
        runTest {
            reset.startPlan(start, 15)
            writeLetter()
            val state = viewModel().content()
            assertEquals(LetterSection.Sealed(opensOn, daysUntil = 21), state.letter)
            assertFalse(state.toString().contains("must stay sealed"))
            assertEquals("old line", state.line)
        }

    @Test
    fun `on its date the letter becomes readable as a short preview`() =
        runTest {
            reset.startPlan(start, 15)
            writeLetter()
            clock.now = Instant.parse("2027-01-31T12:00:00Z")
            val section = assertIs<LetterSection.Readable>(viewModel().content().letter)
            assertEquals("Dear me. This body must stay sealed.\nSecond line.\nThird line.", section.preview)
        }

    @Test
    fun `the preview is capped`() {
        val long = "word ".repeat(200)
        assertEquals(240, LettersViewModel.previewOf(long).length)
    }

    @Test
    fun `without a letter there is nothing to show`() =
        runTest {
            val state = viewModel().content()
            assertNull(state.letter)
            assertNull(state.line)
        }

    @Test
    fun `earlier letters follow the current one, newest first, each sealed until its own date`() =
        runTest {
            letters.save(LetterKind.DAY1, "oldest words", start.minusDays(30), listOf("oldest line"))
            letters.save(LetterKind.DAY1, "still sealed words", opensOn, listOf("sealed line"))
            letters.save(LetterKind.DAY1, "current words", opensOn.plusDays(8), listOf("current line"))

            val state = viewModel().content()

            assertEquals(LetterSection.Sealed(opensOn.plusDays(8), daysUntil = 29), state.letter)
            assertEquals("current line", state.line)
            assertEquals(2, state.earlier.size)
            assertEquals(LetterSection.Sealed(opensOn, daysUntil = 21), state.earlier[0])
            assertEquals("oldest words", assertIs<LetterSection.Readable>(state.earlier[1]).preview)
            assertFalse(state.toString().contains("still sealed words"))
        }

    @Test
    fun `tapping the sealed letter opens the sealed sheet`() =
        runTest {
            writeLetter()
            val vm = viewModel()
            vm.onEvent(LettersEvent.OpenSealedInfo())
            assertEquals(LettersSheet.SealedInfo(), vm.content().sheet)
            vm.onEvent(LettersEvent.DismissSheet)
            assertEquals(LettersSheet.None, vm.content().sheet)
        }

    @Test
    fun `an earlier sealed letter's sheet names its own date`() =
        runTest {
            writeLetter()
            val vm = viewModel()
            vm.onEvent(LettersEvent.OpenSealedInfo(opensOn))
            assertEquals(LettersSheet.SealedInfo(opensOn), vm.content().sheet)
        }

    @Test
    fun `an earlier letter still sealed never yields its text and stays unopened`() =
        runTest {
            val sealed = writeLetter()
            letters.save(LetterKind.DAY1, "current words", opensOn.plusDays(8), emptyList())

            listOf(sealed, 99L).forEach { id ->
                val vm = LetterViewModel(letters, id, clock)
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
                assertEquals(LetterUiState.Unavailable, vm.state.value)
            }

            assertTrue(letters.observeAll().first().all { it.openedAt == null })
        }

    @Test
    fun `opening an earlier letter shows all of it and marks only that one`() =
        runTest {
            writeLetter()
            letters.save(LetterKind.DAY1, "current words", opensOn.plusDays(8), emptyList())
            clock.now = Instant.parse("2027-01-31T12:00:00Z")
            val list = viewModel()
            val id = assertIs<LetterSection.Readable>(list.content().earlier.single()).id

            val vm = LetterViewModel(letters, id, clock)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }

            assertEquals(body, assertIs<LetterUiState.Content>(vm.state.value).body)
            val (current, earlier) = letters.observeAll().first()
            assertEquals(clock.now.toEpochMilli(), earlier.openedAt)
            assertNull(current.openedAt)
        }

    @Test
    fun `changing the line keeps the letter text and saves only the new line`() =
        runTest {
            writeLetter()
            val vm = viewModel()
            vm.onEvent(LettersEvent.OpenChangeLine)
            val opened = assertIs<LettersSheet.ChangeLine>(vm.content().sheet)
            assertEquals("old line", opened.draft)
            assertFalse(opened.canSave)

            vm.onEvent(LettersEvent.ChangeLineText("  a fresh line  "))
            assertTrue(assertIs<LettersSheet.ChangeLine>(vm.content().sheet).canSave)
            vm.onEvent(LettersEvent.SaveLine)

            val saved = letters.get(LetterKind.DAY1)
            assertEquals(listOf("a fresh line"), saved?.blockScreenLines)
            assertEquals(body, saved?.body)
            assertEquals(opensOn, saved?.unlockOn)
            assertEquals("a fresh line", vm.content().line)
            assertEquals(LettersSheet.None, vm.content().sheet)
        }

    @Test
    fun `a blank line cannot be saved and the field stops at 120 characters`() =
        runTest {
            writeLetter()
            val vm = viewModel()
            vm.onEvent(LettersEvent.OpenChangeLine)
            vm.onEvent(LettersEvent.ChangeLineText("   "))
            assertFalse(assertIs<LettersSheet.ChangeLine>(vm.content().sheet).canSave)
            vm.onEvent(LettersEvent.SaveLine)
            assertEquals(listOf("old line", "other"), letters.get(LetterKind.DAY1)?.blockScreenLines)

            vm.onEvent(LettersEvent.ChangeLineText("y".repeat(300)))
            assertEquals(LINE_MAX_LENGTH, assertIs<LettersSheet.ChangeLine>(vm.content().sheet).draft.length)
        }

    @Test
    fun `blocking paused is shown during a running reset and re-read on resume`() =
        runTest {
            reset.startPlan(start, 15)
            val vm = viewModel()
            assertFalse(vm.content().blockingPaused)
            blockingOn = false
            vm.onResume()
            assertTrue(vm.content().blockingPaused)
        }

    @Test
    fun `the banner also shows while blocking is kept`() =
        runTest {
            reset.startPlan(start, 15)
            reset.markKeptBlocking()
            blockingOn = false
            assertTrue(viewModel().content().blockingPaused)
        }

    @Test
    fun `no banner when there is no running reset`() =
        runTest {
            blockingOn = false
            assertFalse(viewModel().content().blockingPaused)
        }
}
