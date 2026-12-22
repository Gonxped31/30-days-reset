package com.thirtydayreset.app.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PlayMappingTest {
    private val today = LocalDate.parse("2027-01-02")
    private val active = Entitlement(Entitlement.Standing.ACTIVE, Plan.MONTHLY, purchaseTimeMs = 1_000, hadSubscription = true)

    @Test
    fun `the catalog takes prices from the recurring phase and the trial from the free one`() {
        val catalog = catalogFrom(ProductSnapshot(listOf(yearlyBase, trialOffer, monthlyBase)), today)
        assertEquals(
            Catalog.Loaded(PlanOffer(Plan.YEARLY, "Y-PRICE"), PlanOffer(Plan.MONTHLY, "M-PRICE"), trialDays = 7),
            catalog,
        )
    }

    @Test
    fun `without an eligible trial offer the base plan is sold`() {
        val offers = listOf(yearlyBase, monthlyBase)
        assertNull(assertIs<Catalog.Loaded>(catalogFrom(ProductSnapshot(offers), today)).trialDays)
        assertEquals(yearlyBase, offerFor(offers, Plan.YEARLY))
    }

    @Test
    fun `monthly never takes an offer`() {
        val promo = OfferSnapshot("monthly", "promo", "t-promo", listOf(phase("Free", 0, "P1W", 1)))
        assertEquals(monthlyBase, offerFor(listOf(promo, monthlyBase), Plan.MONTHLY))
    }

    @Test
    fun `trial length follows the period and the cycle count`() {
        fun days(
            period: String,
            cycles: Int,
        ): Int? {
            val offer = OfferSnapshot("yearly", "o", "t", listOf(phase("Free", 0, period, cycles), phase("Y", 1, "P1Y")))
            return assertIs<Catalog.Loaded>(catalogFrom(ProductSnapshot(listOf(offer, monthlyBase)), today)).trialDays
        }
        assertEquals(3, days("P3D", 1))
        assertEquals(14, days("P1W", 2))
        assertEquals(31, days("P1M", 1))
    }

    @Test
    fun `a missing product or plan means no catalog`() {
        assertEquals(Catalog.Unavailable, catalogFrom(null, today))
        assertEquals(Catalog.Unavailable, catalogFrom(ProductSnapshot(listOf(yearlyBase)), today))
    }

    @Test
    fun `an empty answer ends a subscription and leaves a newcomer with nothing`() {
        assertEquals(Entitlement.Standing.EXPIRED, entitlementAfterQuery(active, emptyList(), null).standing)
        assertEquals(Entitlement(), entitlementAfterQuery(Entitlement(), emptyList(), null))
    }

    @Test
    fun `a declined pending purchase after an expiry still reads as ended`() {
        val expired = entitlementAfterQuery(active, emptyList(), null)
        val pending = entitlementAfterQuery(expired, listOf(purchase(PurchaseState.PENDING)), null)
        assertEquals(Entitlement.Standing.PENDING, pending.standing)
        assertEquals(Entitlement.Standing.EXPIRED, entitlementAfterQuery(pending, emptyList(), null).standing)
    }

    @Test
    fun `a suspended subscription is on hold`() {
        val held = entitlementAfterQuery(active, listOf(purchase(suspended = true)), null)
        assertEquals(SubscriptionStatus.OnHold(Plan.MONTHLY), held.toStatus(Instant.EPOCH))
    }

    @Test
    fun `an unknown purchase state changes nothing`() {
        assertEquals(active, entitlementAfterQuery(active, listOf(purchase(PurchaseState.UNKNOWN)), null))
    }

    @Test
    fun `a new purchase does not inherit the remembered plan`() {
        val next = entitlementAfterQuery(active, listOf(purchase(time = 2_000)), null)
        assertEquals(SubscriptionStatus.Active(null, null), next.toStatus(Instant.EPOCH))
    }

    @Test
    fun `a launched trial runs one period from the purchase and then reads as active`() {
        val entitlement = entitlementAfterQuery(Entitlement(), listOf(purchase(time = 0)), LaunchRecord(Plan.YEARLY, "P7D"))
        val end = Instant.EPOCH.plusSeconds(7 * 86_400)
        assertEquals(SubscriptionStatus.Trial(Plan.YEARLY, end), entitlement.toStatus(Instant.EPOCH))
        assertEquals(SubscriptionStatus.Active(Plan.YEARLY, null), entitlement.toStatus(end))
    }

    @Test
    fun `a listener callback never takes access away`() {
        val pendingChange = listOf(purchase(PurchaseState.PENDING, time = 2_000))
        assertEquals(active, entitlementAfterUpdate(active, pendingChange, null))
        assertEquals(active, entitlementAfterUpdate(active, emptyList(), null))
    }

    @Test
    fun `response codes become purchase results`() {
        fun finished(result: PurchaseResult) = UpdateOutcome.Finished(result)
        assertEquals(finished(PurchaseResult.SUCCESS), updateOutcome(BillingResponseCode.OK, listOf(purchase())))
        assertEquals(finished(PurchaseResult.PENDING), updateOutcome(BillingResponseCode.OK, listOf(purchase(PurchaseState.PENDING))))
        assertEquals(finished(PurchaseResult.CANCELLED), updateOutcome(BillingResponseCode.USER_CANCELED, emptyList()))
        assertEquals(finished(PurchaseResult.UNAVAILABLE), updateOutcome(BillingResponseCode.NETWORK_ERROR, emptyList()))
        assertEquals(UpdateOutcome.AlreadyOwned, updateOutcome(BillingResponseCode.ITEM_ALREADY_OWNED, emptyList()))
        assertEquals(UpdateOutcome.AlreadyOwned, updateOutcome(BillingResponseCode.OK, emptyList()))
    }
}
