package com.thirtydayreset.app.feature.paywall

import app.cash.turbine.test
import com.thirtydayreset.app.billing.Catalog
import com.thirtydayreset.app.billing.FakeSubscriptionRepository
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.PurchaseResult
import com.thirtydayreset.app.billing.RestoreResult
import com.thirtydayreset.app.billing.SubscriptionRepository
import com.thirtydayreset.app.billing.SubscriptionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallViewModelTest {
    private val repo = FakeSubscriptionRepository(now = { Instant.parse("2027-01-02T12:00:00Z") }, trialDays = 7)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): PaywallViewModel {
        val vm = PaywallViewModel(repo, defaultTrialDays = 7)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
        return vm
    }

    @Test
    fun `yearly is preselected and the prices come from the catalog`() =
        runTest {
            val vm = viewModel()
            val state = vm.state.value
            assertEquals(Plan.YEARLY, state.selected)
            assertEquals(PaywallPrices.Loaded("\$29.99", "\$7.99"), state.prices)
            assertEquals(7, state.trialDays)
            assertEquals(PaywallPrimary.StartTrial(7), state.primary)
            assertNull(state.banner)
        }

    @Test
    fun `prices still loading show a disabled primary and keep the configured trial length`() =
        runTest {
            // The view model is not created through viewModel(): the catalog never loads here.
            val vm = PaywallViewModel(StuckCatalog(), defaultTrialDays = 7)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { } }
            assertEquals(PaywallPrices.Loading, vm.state.value.prices)
            assertEquals(PaywallPrimary.Loading, vm.state.value.primary)
            assertEquals(7, vm.state.value.trialDays)
        }

    @Test
    fun `choosing monthly turns the primary into Subscribe with the monthly price`() =
        runTest {
            val vm = viewModel()
            vm.onEvent(PaywallEvent.SelectPlan(Plan.MONTHLY))
            assertEquals(PaywallPrimary.Subscribe(Plan.MONTHLY, "\$7.99"), vm.state.value.primary)
            vm.onEvent(PaywallEvent.SelectPlan(Plan.YEARLY))
            assertEquals(PaywallPrimary.StartTrial(7), vm.state.value.primary)
        }

    @Test
    fun `a person who already had the trial is asked to subscribe, yearly or monthly`() =
        runTest {
            repo.trialUsedBefore = true
            val vm = viewModel()
            assertNull(vm.state.value.trialDays)
            assertEquals(PaywallPrimary.Subscribe(Plan.YEARLY, "\$29.99"), vm.state.value.primary)
        }

    @Test
    fun `starting the trial leaves the paywall and starts the trial`() =
        runTest {
            val vm = viewModel()
            vm.effects.test {
                vm.onEvent(PaywallEvent.PrimaryClicked)
                assertEquals(PaywallEffect.Leave, awaitItem())
            }
            assertIs<SubscriptionStatus.Trial>(repo.status.value)
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun `cancelling the Play sheet stays on screen without a message`() =
        runTest {
            repo.nextPurchaseResult = PurchaseResult.CANCELLED
            val vm = viewModel()
            vm.effects.test {
                vm.onEvent(PaywallEvent.PrimaryClicked)
                expectNoEvents()
            }
            assertEquals(SubscriptionStatus.None, repo.status.value)
            assertNull(vm.state.value.banner)
            assertFalse(vm.state.value.busy)
        }

    @Test
    fun `a pending payment shows the banner and Back to the app leaves`() =
        runTest {
            repo.nextPurchaseResult = PurchaseResult.PENDING
            val vm = viewModel()
            vm.effects.test {
                vm.onEvent(PaywallEvent.PrimaryClicked)
                expectNoEvents()
                assertEquals(PaywallBanner.PAYMENT_PENDING, vm.state.value.banner)
                assertEquals(PaywallPrimary.BackToApp, vm.state.value.primary)
                vm.onEvent(PaywallEvent.PrimaryClicked)
                assertEquals(PaywallEffect.Leave, awaitItem())
            }
        }

    @Test
    fun `offline shows the banner and no prices, and Try again loads them`() =
        runTest {
            repo.billingAvailable = false
            val vm = viewModel()
            assertEquals(PaywallPrices.Unavailable, vm.state.value.prices)
            assertEquals(PaywallBanner.OFFLINE, vm.state.value.banner)
            assertEquals(PaywallPrimary.TryAgain, vm.state.value.primary)
            repo.billingAvailable = true
            vm.onEvent(PaywallEvent.PrimaryClicked)
            assertIs<PaywallPrices.Loaded>(vm.state.value.prices)
            assertNull(vm.state.value.banner)
        }

    @Test
    fun `a purchase that cannot reach Play ends up on the offline banner`() =
        runTest {
            val vm = viewModel()
            repo.billingAvailable = false
            vm.onEvent(PaywallEvent.PrimaryClicked)
            assertEquals(PaywallBanner.OFFLINE, vm.state.value.banner)
        }

    @Test
    fun `closing leaves and subscribes to nothing`() =
        runTest {
            val vm = viewModel()
            vm.effects.test {
                vm.onEvent(PaywallEvent.Close)
                assertEquals(PaywallEffect.Leave, awaitItem())
            }
            assertEquals(SubscriptionStatus.None, repo.status.value)
        }

    @Test
    fun `restore leaves when a purchase is found and says when there is none`() =
        runTest {
            val vm = viewModel()
            vm.effects.test {
                repo.billingAvailable = false
                vm.onEvent(PaywallEvent.RestoreClicked)
                expectNoEvents()
                repo.billingAvailable = true
                vm.onEvent(PaywallEvent.RestoreClicked)
                assertEquals(PaywallEffect.NothingToRestore, awaitItem())
                // A pending purchase was found; its banner already says so.
                repo.setStatus(SubscriptionStatus.Pending)
                vm.onEvent(PaywallEvent.RestoreClicked)
                expectNoEvents()
                repo.restorable = SubscriptionStatus.Active(Plan.YEARLY, Instant.parse("2028-01-02T12:00:00Z"))
                vm.onEvent(PaywallEvent.RestoreClicked)
                assertEquals(PaywallEffect.Leave, awaitItem())
            }
        }
}

/** A catalog that never answers, to look at the loading state. */
private class StuckCatalog : SubscriptionRepository {
    override val status = MutableStateFlow<SubscriptionStatus>(SubscriptionStatus.None)
    override val catalog = MutableStateFlow<Catalog>(Catalog.Loading)

    override suspend fun refreshCatalog() = Unit

    override suspend fun purchase(plan: Plan) = PurchaseResult.UNAVAILABLE

    override suspend fun restore() = RestoreResult.UNAVAILABLE
}
