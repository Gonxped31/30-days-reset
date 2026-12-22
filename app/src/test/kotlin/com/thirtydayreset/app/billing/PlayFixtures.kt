package com.thirtydayreset.app.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import kotlinx.coroutines.awaitCancellation

internal fun phase(
    price: String,
    micros: Long,
    period: String,
    cycles: Int = 0,
) = PricingPhaseSnapshot(price, micros, period, cycles)

internal val trialOffer =
    OfferSnapshot("yearly", "trial", "t-trial", listOf(phase("Free", 0, "P1W", 1), phase("Y-PRICE", 29_990_000, "P1Y")))
internal val yearlyBase = OfferSnapshot("yearly", null, "t-yearly", listOf(phase("Y-PRICE", 29_990_000, "P1Y")))
internal val monthlyBase = OfferSnapshot("monthly", null, "t-monthly", listOf(phase("M-PRICE", 7_990_000, "P1M")))

internal fun purchase(
    state: PurchaseState = PurchaseState.PURCHASED,
    suspended: Boolean = false,
    acknowledged: Boolean = true,
    time: Long = 1_000,
    token: String = "token",
    products: List<String> = listOf(SubscriptionConfig.PRODUCT_ID),
) = PurchaseSnapshot(products, state, suspended, acknowledged, time, token)

internal class MemoryEntitlementStore(
    override var entitlement: Entitlement = Entitlement(),
    override var launch: LaunchRecord? = null,
) : EntitlementStore

internal class FakeGateway : BillingGateway {
    var product: PlayReply<ProductSnapshot?> =
        PlayReply(BillingResponseCode.OK, ProductSnapshot(listOf(yearlyBase, trialOffer, monthlyBase)))
    var owned: PlayReply<List<PurchaseSnapshot>> = PlayReply(BillingResponseCode.OK, emptyList())
    var acknowledgeCode = BillingResponseCode.OK
    var launchCode = BillingResponseCode.OK
    var queryNeverAnswers = false
    val acknowledged = mutableListOf<String>()
    val launched = mutableListOf<OfferSnapshot>()
    var queries = 0
    private var listener: (PlayReply<List<PurchaseSnapshot>>) -> Unit = {}

    override fun setPurchasesListener(listener: (PlayReply<List<PurchaseSnapshot>>) -> Unit) {
        this.listener = listener
    }

    fun emit(
        code: Int,
        vararg purchases: PurchaseSnapshot,
    ) = listener(PlayReply(code, purchases.toList()))

    override suspend fun queryProduct(productId: String) = product

    override suspend fun queryPurchases(): PlayReply<List<PurchaseSnapshot>> {
        queries++
        if (queryNeverAnswers) awaitCancellation()
        return owned
    }

    override suspend fun acknowledge(purchaseToken: String): Int {
        acknowledged += purchaseToken
        return acknowledgeCode
    }

    override suspend fun launchPurchase(
        product: ProductSnapshot,
        offer: OfferSnapshot,
    ): Int {
        launched += offer
        return launchCode
    }
}
