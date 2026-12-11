package com.thirtydayreset.app.feature.permissions

import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsHandoffViewModelTest {
    private var serviceOn = false
    private val viewModel = SettingsHandoffViewModel(isServiceOn = { serviceOn }, autoContinueMillis = 1_500)

    @Test
    fun `before the person opens settings the steps are shown`() =
        runTest {
            viewModel.onResumed()
            assertEquals(HandoffStage.Steps, viewModel.state.value.stage)
        }

    @Test
    fun `back from settings with the service still off says it is not on yet`() =
        runTest {
            viewModel.onSettingsOpened()
            viewModel.onResumed()
            assertEquals(HandoffStage.NotEnabled, viewModel.state.value.stage)
        }

    @Test
    fun `back from settings with the service on shows blocking is on then continues after 1_5 seconds`() =
        runTest {
            viewModel.done.test {
                viewModel.onSettingsOpened()
                serviceOn = true
                backgroundScope.launch { viewModel.onResumed() }
                runCurrent()
                assertEquals(HandoffStage.Enabled, viewModel.state.value.stage)
                expectNoEvents()

                advanceTimeBy(1_499)
                expectNoEvents()
                advanceTimeBy(2)
                awaitItem()
            }
        }

    @Test
    fun `try again after not-on can still succeed`() =
        runTest {
            viewModel.onSettingsOpened()
            viewModel.onResumed()
            assertEquals(HandoffStage.NotEnabled, viewModel.state.value.stage)

            viewModel.onSettingsOpened()
            serviceOn = true
            backgroundScope.launch { viewModel.onResumed() }
            runCurrent()
            assertEquals(HandoffStage.Enabled, viewModel.state.value.stage)
        }

    @Test
    fun `tapping continue finishes once even if the timer also fires`() =
        runTest {
            viewModel.done.test {
                serviceOn = true
                backgroundScope.launch { viewModel.onResumed() }
                runCurrent()
                viewModel.onContinue()
                awaitItem()
                advanceTimeBy(5_000)
                expectNoEvents()
            }
        }

    @Test
    fun `continue does nothing while the service is off`() =
        runTest {
            viewModel.done.test {
                viewModel.onSettingsOpened()
                viewModel.onResumed()
                viewModel.onContinue()
                expectNoEvents()
            }
        }
}

class DisclosureViewModelTest {
    @Test
    fun `a service that is already on skips the disclosure`() {
        assertTrue(DisclosureViewModel { true }.serviceAlreadyOn)
        assertFalse(DisclosureViewModel { false }.serviceAlreadyOn)
    }

    @Test
    fun `not now opens the sheet and dismissing it only closes it`() {
        val viewModel = DisclosureViewModel { false }
        viewModel.onNotNow()
        assertTrue(viewModel.state.value.notNowSheetVisible)
        viewModel.onSheetDismissed()
        assertFalse(viewModel.state.value.notNowSheetVisible)
    }
}

class NotificationsStepTest {
    @Test
    fun `Android 13 and newer asks`() {
        assertTrue(NotificationsStep.shouldAsk(sdkInt = 33, alreadyGranted = false))
        assertTrue(NotificationsStep.shouldAsk(sdkInt = 36, alreadyGranted = false))
    }

    @Test
    fun `Android 12 and older skips the prompt`() {
        assertFalse(NotificationsStep.shouldAsk(sdkInt = 32, alreadyGranted = false))
        assertFalse(NotificationsStep.shouldAsk(sdkInt = 28, alreadyGranted = false))
    }

    @Test
    fun `already allowed skips the prompt`() {
        assertFalse(NotificationsStep.shouldAsk(sdkInt = 34, alreadyGranted = true))
    }
}
