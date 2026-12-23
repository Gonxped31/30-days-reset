package com.thirtydayreset.app.feature.settings

import app.cash.turbine.test
import com.thirtydayreset.app.billing.FakeSubscriptionRepository
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.SubscriptionStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubscriptionViewModelTest : MainDispatcherTest() {
    private val active = SubscriptionStatus.Active(Plan.YEARLY, renewsAt = null)
    private val subscription =
        FakeSubscriptionRepository(yearlyPrice = "Y-PRICE", monthlyPrice = "M-PRICE", initialStatus = active)

    @Test
    fun `loads the price when the screen opens`() =
        runTest {
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)
            assertEquals(Plan.YEARLY, vm.state.value.plan)
            assertEquals("Y-PRICE", vm.state.value.price)
        }

    @Test
    fun `shows the plan without a price when Google Play cannot be reached`() =
        runTest {
            subscription.billingAvailable = false
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)
            assertEquals(Plan.YEARLY, vm.state.value.plan)
            assertNull(vm.state.value.price)
            assertFalse(vm.state.value.restoreUnavailable)
        }

    @Test
    fun `drops the plan when the subscription ends while the screen is open`() =
        runTest {
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)

            listOf(SubscriptionStatus.Expired, SubscriptionStatus.None).forEach { ended ->
                subscription.setStatus(active)
                subscription.setStatus(ended)
                assertEquals(SubscriptionUiState(text = PlanText.NotSubscribed), vm.state.value)
            }
        }

    @Test
    fun `restore shows what Google Play finds`() =
        runTest {
            subscription.restorable = SubscriptionStatus.Active(Plan.MONTHLY, renewsAt = null)
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)

            vm.restore()

            assertEquals(Plan.MONTHLY, vm.state.value.plan)
            assertEquals("M-PRICE", vm.state.value.price)
            assertFalse(vm.state.value.restoreUnavailable)
        }

    @Test
    fun `restore with nothing to find changes nothing`() =
        runTest {
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)
            val before = vm.state.value

            vm.nothingToRestore.test {
                vm.restore()
                awaitItem()
            }

            assertEquals(before, vm.state.value)
        }

    @Test
    fun `restore says when Google Play cannot be reached, until a later try works`() =
        runTest {
            val vm = SubscriptionViewModel(subscription)
            keepActive(vm.state)
            subscription.billingAvailable = false

            vm.nothingToRestore.test {
                vm.restore()
                expectNoEvents()
            }
            assertTrue(vm.state.value.restoreUnavailable)
            assertNull(vm.state.value.price)

            subscription.billingAvailable = true
            vm.restore()
            assertFalse(vm.state.value.restoreUnavailable)
        }
}
