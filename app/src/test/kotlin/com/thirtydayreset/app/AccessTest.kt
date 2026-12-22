package com.thirtydayreset.app

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.thirtydayreset.app.billing.Entitlement
import com.thirtydayreset.app.billing.FakeGateway
import com.thirtydayreset.app.billing.FakeSubscriptionRepository
import com.thirtydayreset.app.billing.MemoryEntitlementStore
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.PlayReply
import com.thirtydayreset.app.billing.PlaySubscriptionRepository
import com.thirtydayreset.app.billing.RestoreResult
import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.data.FakeUnlockRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AccessTest {
    private val later = Instant.parse("2027-02-01T00:00:00Z")

    private val expected =
        mapOf(
            SubscriptionStatus.None to false,
            SubscriptionStatus.Pending to false,
            SubscriptionStatus.Trial(Plan.YEARLY, later) to true,
            SubscriptionStatus.Active(Plan.MONTHLY, null) to true,
            SubscriptionStatus.Active(null, later) to true,
            SubscriptionStatus.GracePeriod(Plan.YEARLY) to true,
            SubscriptionStatus.OnHold(Plan.YEARLY) to false,
            SubscriptionStatus.Expired to false,
        )

    @Test
    fun `with Play Billing in the build, access follows the status`() {
        expected.forEach { (status, access) -> assertEquals(access, hasAccess(true, status), status.toString()) }
    }

    @Test
    fun `without Play Billing in the build, everyone has access`() {
        expected.keys.forEach { assertTrue(hasAccess(false, it), it.toString()) }
    }

    @Test
    fun `access changes with the status, and only with the build flag on`() =
        runTest {
            val repo = FakeSubscriptionRepository()
            val scope = backgroundScope
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val on = accessState(true, repo.status, kotlinx.coroutines.CoroutineScope(scope.coroutineContext + dispatcher))
            val off = accessState(false, repo.status, scope)
            assertFalse(on.value)
            assertTrue(off.value)

            repo.setStatus(SubscriptionStatus.Active(Plan.MONTHLY, null))
            assertTrue(on.value)
            repo.setStatus(SubscriptionStatus.Expired)
            assertFalse(on.value)
            assertTrue(off.value)
        }

    @Test
    fun `an offline or failed Play query does not pause blocking`() =
        runTest {
            val active = Entitlement(Entitlement.Standing.ACTIVE, Plan.MONTHLY, purchaseTimeMs = 1_000, hadSubscription = true)
            val gateway = FakeGateway()
            gateway.owned = PlayReply(BillingResponseCode.SERVICE_UNAVAILABLE, emptyList())
            val repo =
                PlaySubscriptionRepository(
                    gateway = gateway,
                    store = MemoryEntitlementStore(active),
                    scope = backgroundScope,
                    now = { Instant.EPOCH },
                )
            val access = accessState(true, repo.status, backgroundScope)
            val reset = FakeResetRepository().also { it.startPlan(LocalDate.parse("2027-01-02"), unlockMinutes = 15) }
            val config = { blockConfigFlow(reset, FakeBlockedAppRepository(), FakeUnlockRepository(), access) }

            assertTrue(config().first().resetActive)
            assertEquals(RestoreResult.UNAVAILABLE, repo.restore())
            assertTrue(access.value)
            assertTrue(config().first().resetActive)
        }
}
