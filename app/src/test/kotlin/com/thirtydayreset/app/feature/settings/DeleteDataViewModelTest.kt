package com.thirtydayreset.app.feature.settings

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteDataViewModelTest : MainDispatcherTest() {
    private val events = mutableListOf<String>()

    private fun viewModel(wipe: LocalWipe) = DeleteDataViewModel(wipe, { events += "restart" }, UnconfinedTestDispatcher())

    @Test
    fun `starts on the confirm screen and the checkbox is optional`() {
        val vm = viewModel { events += "wipe" }
        assertEquals(DeletePhase.Confirm, vm.state.value.phase)
        assertFalse(vm.state.value.exported)
        vm.onExportedChange(true)
        assertTrue(vm.state.value.exported)
    }

    @Test
    fun `wipes the phone data and then restarts the app, in that order`() =
        runTest {
            val vm = viewModel { events += "wipe" }
            vm.onDelete()
            assertEquals(listOf("wipe", "restart"), events)
        }

    @Test
    fun `deleting does not need the checkbox`() =
        runTest {
            val vm = viewModel { events += "wipe" }
            assertFalse(vm.state.value.exported)
            vm.onDelete()
            assertEquals(listOf("wipe", "restart"), events)
        }

    @Test
    fun `a failed wipe shows the error, does not restart, and can be retried`() =
        runTest {
            var fail = true
            val vm =
                viewModel {
                    events += "wipe"
                    if (fail) error("disk")
                }
            vm.onDelete()
            assertEquals(DeletePhase.Failed, vm.state.value.phase)
            assertEquals(listOf("wipe"), events)

            fail = false
            vm.onDelete()
            assertEquals(listOf("wipe", "wipe", "restart"), events)
        }
}
