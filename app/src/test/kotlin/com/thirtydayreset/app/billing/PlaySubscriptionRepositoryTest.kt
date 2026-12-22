package com.thirtydayreset.app.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaySubscriptionRepositoryTest {
    private val gateway = FakeGateway()
    private val store = MemoryEntitlementStore()
    private val active = Entitlement(Entitlement.Standing.ACTIVE, Plan.MONTHLY, purchaseTimeMs = 1_000, hadSubscription = true)

    private fun TestScope.repo() =
        PlaySubscriptionRepository(
            gateway = gateway,
            store = store,
            scope = backgroundScope,
            now = { Instant.EPOCH },
            today = { LocalDate.parse("2027-01-02") },
        )

    private fun own(vararg purchases: PurchaseSnapshot) {
        gateway.owned = PlayReply(BillingResponseCode.OK, purchases.toList())
    }

    @Test
    fun `an offline start keeps the cached access`() =
        runTest {
            store.entitlement = active
            gateway.owned = PlayReply(BillingResponseCode.SERVICE_UNAVAILABLE, emptyList())
            val repo = repo()
            assertTrue(repo.status.value.hasAccess)
            assertEquals(RestoreResult.UNAVAILABLE, repo.restore())
            assertTrue(repo.status.value.hasAccess)
            assertEquals(active, store.entitlement)
        }

    @Test
    fun `a query that never answers gives up and keeps the status`() =
        runTest {
            store.entitlement = active
            gateway.queryNeverAnswers = true
            val repo = repo()
            assertEquals(RestoreResult.UNAVAILABLE, repo.restore())
            assertTrue(repo.status.value.hasAccess)
        }

    @Test
    fun `an empty successful query ends the subscription`() =
        runTest {
            store.entitlement = active
            val repo = repo()
            assertEquals(RestoreResult.NOTHING_TO_RESTORE, repo.restore())
            assertEquals(SubscriptionStatus.Expired, repo.status.value)
        }

    @Test
    fun `other products are ignored`() =
        runTest {
            own(purchase(products = listOf("something_else")))
            assertEquals(RestoreResult.NOTHING_TO_RESTORE, repo().restore())
        }

    @Test
    fun `restore finds a purchase and acknowledges it`() =
        runTest {
            own(purchase(acknowledged = false))
            val repo = repo()
            assertEquals(RestoreResult.RESTORED, repo.restore())
            assertEquals(SubscriptionStatus.Active(null, null), repo.status.value)
            assertEquals(listOf("token"), gateway.acknowledged)
        }

    @Test
    fun `a failed acknowledge is tried again on the next refresh`() =
        runTest {
            own(purchase(acknowledged = false))
            gateway.acknowledgeCode = BillingResponseCode.ERROR
            val repo = repo()
            repo.refreshPurchases()
            runCurrent()
            gateway.acknowledgeCode = BillingResponseCode.OK
            repo.refreshPurchases()
            runCurrent()
            assertEquals(2, gateway.acknowledged.size)
            assertTrue(repo.status.value.hasAccess)
        }

    @Test
    fun `a pending purchase is not acknowledged`() =
        runTest {
            own(purchase(PurchaseState.PENDING, acknowledged = false))
            val repo = repo()
            assertEquals(RestoreResult.NOTHING_TO_RESTORE, repo.restore())
            assertEquals(SubscriptionStatus.Pending, repo.status.value)
            assertTrue(gateway.acknowledged.isEmpty())
        }

    @Test
    fun `the catalog comes from Play and is unavailable when Play is`() =
        runTest {
            val repo = repo()
            repo.refreshCatalog()
            assertIs<Catalog.Loaded>(repo.catalog.value)
            gateway.product = PlayReply(BillingResponseCode.BILLING_UNAVAILABLE, null)
            repo.refreshCatalog()
            assertEquals(Catalog.Unavailable, repo.catalog.value)
            assertEquals(PurchaseResult.UNAVAILABLE, repo.purchase(Plan.YEARLY))
            assertTrue(gateway.launched.isEmpty())
        }

    @Test
    fun `a yearly purchase takes the trial offer and reports success once`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.YEARLY) }
            runCurrent()
            assertEquals(listOf(trialOffer), gateway.launched)
            gateway.emit(BillingResponseCode.OK, purchase(acknowledged = false, time = 0))
            gateway.emit(BillingResponseCode.USER_CANCELED)
            runCurrent()
            assertEquals(PurchaseResult.SUCCESS, result.await())
            assertIs<SubscriptionStatus.Trial>(repo.status.value)
            assertEquals(listOf("token"), gateway.acknowledged)
            assertNull(store.launch)
        }

    @Test
    fun `cancelling the sheet changes nothing`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.MONTHLY) }
            runCurrent()
            gateway.emit(BillingResponseCode.USER_CANCELED)
            assertEquals(PurchaseResult.CANCELLED, result.await())
            assertEquals(SubscriptionStatus.None, repo.status.value)
            assertNull(store.launch)
        }

    @Test
    fun `a pending purchase keeps its plan until it completes`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.MONTHLY) }
            runCurrent()
            own(purchase(PurchaseState.PENDING))
            gateway.emit(BillingResponseCode.OK, purchase(PurchaseState.PENDING))
            assertEquals(PurchaseResult.PENDING, result.await())
            assertEquals(SubscriptionStatus.Pending, repo.status.value)
            own(purchase(time = 5_000))
            repo.restore()
            assertEquals(SubscriptionStatus.Active(Plan.MONTHLY, null), repo.status.value)
        }

    @Test
    fun `already owned answers from what Play says is owned`() =
        runTest {
            gateway.launchCode = BillingResponseCode.ITEM_ALREADY_OWNED
            own(purchase())
            val repo = repo()
            assertEquals(PurchaseResult.SUCCESS, repo.purchase(Plan.YEARLY))
            assertEquals(SubscriptionStatus.Active(null, null), repo.status.value)
        }

    @Test
    fun `already owned from the listener is resolved too`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.YEARLY) }
            runCurrent()
            own(purchase())
            gateway.emit(BillingResponseCode.ITEM_ALREADY_OWNED)
            assertEquals(PurchaseResult.SUCCESS, result.await())
        }

    @Test
    fun `a second purchase while one is open does nothing`() =
        runTest {
            val repo = repo()
            val first = async { repo.purchase(Plan.YEARLY) }
            runCurrent()
            assertEquals(PurchaseResult.CANCELLED, repo.purchase(Plan.MONTHLY))
            assertEquals(1, gateway.launched.size)
            gateway.emit(BillingResponseCode.USER_CANCELED)
            first.await()
        }

    @Test
    fun `a purchase nobody answers times out`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.YEARLY) }
            advanceTimeBy(PlaySubscriptionRepository.PURCHASE_TIMEOUT_MS + 1)
            assertEquals(PurchaseResult.CANCELLED, result.await())
        }

    @Test
    fun `coming back without a callback ends the purchase, unless the app left again`() =
        runTest {
            val repo = repo()
            val result = async { repo.purchase(Plan.YEARLY) }
            runCurrent()
            repo.onResume()
            repo.onPause()
            advanceTimeBy(PlaySubscriptionRepository.RESUME_GRACE_MS * 2)
            assertFalse(result.isCompleted)
            repo.onResume()
            advanceTimeBy(PlaySubscriptionRepository.RESUME_GRACE_MS + 1)
            assertEquals(PurchaseResult.CANCELLED, result.await())
        }

    @Test
    fun `a callback after giving up still grants access and does not answer the next purchase`() =
        runTest {
            val repo = repo()
            val first = async { repo.purchase(Plan.YEARLY) }
            advanceTimeBy(PlaySubscriptionRepository.PURCHASE_TIMEOUT_MS + 1)
            first.await()
            gateway.emit(BillingResponseCode.OK, purchase())
            assertTrue(repo.status.value.hasAccess)
            val second = async { repo.purchase(Plan.MONTHLY) }
            runCurrent()
            assertFalse(second.isCompleted)
            gateway.emit(BillingResponseCode.USER_CANCELED)
            assertEquals(PurchaseResult.CANCELLED, second.await())
        }
}
