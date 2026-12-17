package com.thirtydayreset.app.billing

import kotlinx.coroutines.test.runTest
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FakeSubscriptionRepositoryTest {
    private val now = Instant.parse("2027-01-02T12:00:00Z")

    private fun repo() = FakeSubscriptionRepository(now = { now }, trialDays = 7, yearlyPrice = "Y1", monthlyPrice = "M1")

    @Test
    fun `starts with nothing and a catalog that is still loading`() {
        val repo = repo()
        assertEquals(SubscriptionStatus.None, repo.status.value)
        assertEquals(Catalog.Loading, repo.catalog.value)
    }

    @Test
    fun `the catalog carries the configured prices and trial length`() =
        runTest {
            val repo = repo()
            repo.refreshCatalog()
            assertEquals(Catalog.Loaded(PlanOffer(Plan.YEARLY, "Y1"), PlanOffer(Plan.MONTHLY, "M1"), trialDays = 7), repo.catalog.value)
        }

    @Test
    fun `a person who used the trial before is not offered it`() =
        runTest {
            val repo = repo().apply { trialUsedBefore = true }
            repo.refreshCatalog()
            assertEquals(null, assertIs<Catalog.Loaded>(repo.catalog.value).trialDays)
        }

    @Test
    fun `billing unavailable shows in the catalog and blocks purchases`() =
        runTest {
            val repo = repo().apply { billingAvailable = false }
            repo.refreshCatalog()
            assertEquals(Catalog.Unavailable, repo.catalog.value)
            assertEquals(PurchaseResult.UNAVAILABLE, repo.purchase(Plan.YEARLY))
            assertEquals(SubscriptionStatus.None, repo.status.value)
        }

    @Test
    fun `buying yearly starts the trial and the trial is used up`() =
        runTest {
            val repo = repo()
            assertEquals(PurchaseResult.SUCCESS, repo.purchase(Plan.YEARLY))
            assertEquals(SubscriptionStatus.Trial(Plan.YEARLY, now + Duration.ofDays(7)), repo.status.value)
            repo.refreshCatalog()
            assertEquals(null, assertIs<Catalog.Loaded>(repo.catalog.value).trialDays)
        }

    @Test
    fun `monthly has no trial`() =
        runTest {
            val repo = repo()
            repo.purchase(Plan.MONTHLY)
            assertIs<SubscriptionStatus.Active>(repo.status.value)
        }

    @Test
    fun `a pending purchase waits and a cancelled one changes nothing`() =
        runTest {
            val repo = repo()
            repo.nextPurchaseResult = PurchaseResult.CANCELLED
            assertEquals(PurchaseResult.CANCELLED, repo.purchase(Plan.YEARLY))
            assertEquals(SubscriptionStatus.None, repo.status.value)
            repo.nextPurchaseResult = PurchaseResult.PENDING
            repo.purchase(Plan.YEARLY)
            assertEquals(SubscriptionStatus.Pending, repo.status.value)
        }

    @Test
    fun `restore finds a purchase or reports none`() =
        runTest {
            val repo = repo()
            assertEquals(RestoreResult.NOTHING_TO_RESTORE, repo.restore())
            repo.restorable = SubscriptionStatus.Active(Plan.YEARLY, now)
            assertEquals(RestoreResult.RESTORED, repo.restore())
            assertEquals(SubscriptionStatus.Active(Plan.YEARLY, now), repo.status.value)
        }

    @Test
    fun `only trial, active and grace period give access`() {
        assertTrue(SubscriptionStatus.Trial(Plan.YEARLY, now).hasAccess)
        assertTrue(SubscriptionStatus.Active(Plan.MONTHLY, now).hasAccess)
        assertTrue(SubscriptionStatus.GracePeriod(Plan.YEARLY).hasAccess)
        assertFalse(SubscriptionStatus.None.hasAccess)
        assertFalse(SubscriptionStatus.Pending.hasAccess)
        assertFalse(SubscriptionStatus.OnHold(Plan.YEARLY).hasAccess)
        assertFalse(SubscriptionStatus.Expired.hasAccess)
    }

    @Test
    fun `the reminder day is two days before the trial ends`() {
        assertEquals(5, SubscriptionConfig.reminderDay(7))
        assertEquals(1, SubscriptionConfig.reminderDay(2))
    }
}
