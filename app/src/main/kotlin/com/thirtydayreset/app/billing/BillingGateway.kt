package com.thirtydayreset.app.billing

/*
 * The part of Play Billing that PlaySubscriptionRepository uses, as plain Kotlin so that the
 * repository and its mapping can be tested on the JVM. PlayBillingGateway is the real one.
 */

/** A Play answer: a `BillingClient.BillingResponseCode` and what came with it. */
data class PlayReply<T>(
    val code: Int,
    val value: T,
)

data class PricingPhaseSnapshot(
    val formattedPrice: String,
    val priceMicros: Long,
    /** ISO-8601, for example `P1W`. */
    val billingPeriod: String,
    val billingCycleCount: Int,
)

data class OfferSnapshot(
    val basePlanId: String,
    /** Null for the base plan itself. */
    val offerId: String?,
    val offerToken: String,
    val phases: List<PricingPhaseSnapshot>,
)

/** The subscription product with the offers this person is eligible for. */
data class ProductSnapshot(
    val offers: List<OfferSnapshot>,
    /** The library's own object, which the gateway needs back to open the purchase sheet. */
    val handle: Any? = null,
)

enum class PurchaseState { PURCHASED, PENDING, UNKNOWN }

data class PurchaseSnapshot(
    val products: List<String>,
    val state: PurchaseState,
    val suspended: Boolean,
    val acknowledged: Boolean,
    val purchaseTimeMs: Long,
    /** Only used to acknowledge. Never stored or logged. */
    val token: String,
) {
    override fun toString(): String = "PurchaseSnapshot(state=$state, suspended=$suspended, acknowledged=$acknowledged)"
}

interface BillingGateway {
    /** Called for every `PurchasesUpdatedListener` callback. */
    fun setPurchasesListener(listener: (PlayReply<List<PurchaseSnapshot>>) -> Unit)

    /** The subscription product, or null when Play does not return it. */
    suspend fun queryProduct(productId: String): PlayReply<ProductSnapshot?>

    /** Current subscriptions, suspended ones included. */
    suspend fun queryPurchases(): PlayReply<List<PurchaseSnapshot>>

    suspend fun acknowledge(purchaseToken: String): Int

    /** Opens the purchase sheet over the current screen and returns the launch response code. */
    suspend fun launchPurchase(
        product: ProductSnapshot,
        offer: OfferSnapshot,
    ): Int
}
