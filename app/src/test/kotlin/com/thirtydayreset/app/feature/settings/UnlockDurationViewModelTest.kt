package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.core.data.FakeKeyRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.UnlockWindow
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UnlockDurationViewModelTest : MainDispatcherTest() {
    private val reset = FakeResetRepository()
    private val keys = FakeKeyRepository()

    private suspend fun start(
        minutes: Int,
        paired: Boolean = true,
    ): UnlockDurationViewModel {
        reset.startPlan(LocalDate.of(2027, 1, 2), minutes)
        if (paired) keys.pair(KeyKind.NFC_TAG, "abc123")
        return UnlockDurationViewModel(reset, keys)
    }

    @Test
    fun `offers the durations the data layer allows`() =
        runTest {
            val vm = start(15)
            assertEquals(UnlockWindow.ALLOWED_MINUTES, vm.state.value.options)
        }

    @Test
    fun `a shorter length applies at once`() =
        runTest {
            val vm = start(30)
            keepActive(vm.state)
            vm.onSelect(5)
            assertEquals(5, reset.getPlan()?.unlockMinutes)
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `a longer length waits for the key`() =
        runTest {
            val vm = start(5)
            keepActive(vm.state)
            vm.onSelect(30)
            assertEquals(5, reset.getPlan()?.unlockMinutes)
            assertNotNull(vm.state.value.gate)

            vm.onKeyRead("wrong")
            assertEquals(5, reset.getPlan()?.unlockMinutes)
            assertEquals(
                true,
                vm.state.value.gate
                    ?.wrong,
            )

            vm.onKeyRead("abc123")
            assertEquals(30, reset.getPlan()?.unlockMinutes)
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `cancelling the sheet leaves the length alone`() =
        runTest {
            val vm = start(5)
            keepActive(vm.state)
            vm.onSelect(15)
            vm.onGateCancel()
            assertEquals(5, reset.getPlan()?.unlockMinutes)
            assertNull(vm.state.value.gate)
        }

    @Test
    fun `with no key paired a longer length applies at once`() =
        runTest {
            val vm = start(5, paired = false)
            vm.onSelect(15)
            assertEquals(15, reset.getPlan()?.unlockMinutes)
        }

    @Test
    fun `a length that isn't offered is ignored`() =
        runTest {
            val vm = start(15)
            vm.onSelect(60)
            assertEquals(15, reset.getPlan()?.unlockMinutes)
        }
}
