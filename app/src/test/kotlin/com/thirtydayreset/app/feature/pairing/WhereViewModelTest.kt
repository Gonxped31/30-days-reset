package com.thirtydayreset.app.feature.pairing

import app.cash.turbine.test
import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.KeyKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WhereViewModelTest {
    private val keys = FakeKeyRepository()
    private lateinit var viewModel: WhereViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = WhereViewModel(keys)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `continue is off until there is a place to save`() {
        assertFalse(viewModel.state.value.canContinue)
        viewModel.onChipSelected(LocationChip.SomewhereElse, "Somewhere else")
        assertFalse(viewModel.state.value.canContinue)
        viewModel.onChipSelected(LocationChip.Hallway, "Hallway")
        assertTrue(viewModel.state.value.canContinue)
    }

    @Test
    fun `a chip saves its label on the paired key`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc")
            viewModel.events.test {
                viewModel.onChipSelected(LocationChip.KitchenDrawer, "Kitchen drawer")
                viewModel.onContinue()
                assertEquals(WhereEvent.Done, awaitItem())
            }
            assertEquals("Kitchen drawer", keys.getKey()?.locationLabel)
        }

    @Test
    fun `typing clears the chip and the typed text is saved, trimmed`() =
        runTest {
            keys.pair(KeyKind.QR_CODE, "abc")
            viewModel.onChipSelected(LocationChip.Hallway, "Hallway")
            viewModel.onTextChanged("  Top shelf, blue box ")
            assertEquals(null, viewModel.state.value.selectedChip)
            viewModel.events.test {
                viewModel.onContinue()
                assertEquals(WhereEvent.Done, awaitItem())
            }
            assertEquals("Top shelf, blue box", keys.getKey()?.locationLabel)
        }

    @Test
    fun `picking a chip clears the typed text`() {
        viewModel.onTextChanged("Garage")
        viewModel.onChipSelected(LocationChip.Bookshelf, "Bookshelf")
        assertEquals("", viewModel.state.value.customText)
        assertEquals("Bookshelf", viewModel.state.value.label)
    }

    @Test
    fun `somewhere else stays selected while the person describes the place`() {
        viewModel.onChipSelected(LocationChip.SomewhereElse, "Somewhere else")
        viewModel.onTextChanged("Garage")
        assertEquals(LocationChip.SomewhereElse, viewModel.state.value.selectedChip)
        assertEquals("Garage", viewModel.state.value.label)
    }

    @Test
    fun `the text is cut at 30 characters so the repository never rejects it`() {
        viewModel.onTextChanged("x".repeat(45))
        assertEquals(30, viewModel.state.value.customText.length)
        assertEquals(30, viewModel.state.value.counter)
    }

    @Test
    fun `skip goes on without saving a label`() =
        runTest {
            keys.pair(KeyKind.NFC_TAG, "abc")
            viewModel.events.test {
                viewModel.onSkip()
                assertEquals(WhereEvent.Done, awaitItem())
            }
            assertEquals(null, keys.getKey()?.locationLabel)
        }
}
