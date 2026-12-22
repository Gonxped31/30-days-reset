package com.thirtydayreset.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference

/** The activity in front, for `launchBillingFlow`. Held weakly and dropped on pause. */
class CurrentActivity {
    private var reference = WeakReference<Activity>(null)

    val activity: Activity?
        get() = reference.get()

    fun resumed(activity: Activity) {
        reference = WeakReference(activity)
    }

    fun paused(activity: Activity) {
        if (reference.get() === activity) reference.clear()
    }
}

/**
 * [BillingGateway] on `BillingClient`. A thin translation: decisions live in
 * [PlaySubscriptionRepository]. Callbacks complete a [CompletableDeferred], so one that fires twice
 * is ignored.
 */
class PlayBillingGateway(
    context: Context,
    private val currentActivity: () -> Activity?,
) : BillingGateway {
    private var listener: (PlayReply<List<PurchaseSnapshot>>) -> Unit = {}

    private val client =
        BillingClient
            .newBuilder(context.applicationContext)
            .setListener { result, purchases ->
                listener(PlayReply(result.responseCode, purchases.orEmpty().map { it.toSnapshot() }))
            }.enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()

    private val connectMutex = Mutex()
    private var setup: CompletableDeferred<Int>? = null

    override fun setPurchasesListener(listener: (PlayReply<List<PurchaseSnapshot>>) -> Unit) {
        this.listener = listener
    }

    /** Connects the first time. Later drops are repaired by the library's auto reconnection. */
    private suspend fun connect(): Int =
        connectMutex.withLock {
            val previous = setup
            // Still waiting, or connected before: do not start a second connection.
            val reusable =
                previous != null && (!previous.isCompleted || previous.await() == BillingResponseCode.OK)
            val current = if (reusable) checkNotNull(previous) else startConnection()
            current.await()
        }

    private fun startConnection(): CompletableDeferred<Int> {
        val result = CompletableDeferred<Int>()
        setup = result
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    result.complete(billingResult.responseCode)
                }

                override fun onBillingServiceDisconnected() = Unit
            },
        )
        return result
    }

    override suspend fun queryProduct(productId: String): PlayReply<ProductSnapshot?> {
        val connected = connect()
        if (connected != BillingResponseCode.OK) return PlayReply(connected, null)
        val product =
            QueryProductDetailsParams.Product
                .newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        val reply = CompletableDeferred<PlayReply<ProductSnapshot?>>()
        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build(),
        ) { result, details ->
            val found = details.productDetailsList.firstOrNull { it.productId == productId }
            reply.complete(PlayReply(result.responseCode, found?.toSnapshot()))
        }
        return reply.await()
    }

    override suspend fun queryPurchases(): PlayReply<List<PurchaseSnapshot>> {
        val connected = connect()
        if (connected != BillingResponseCode.OK) return PlayReply(connected, emptyList())
        val params =
            QueryPurchasesParams
                .newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                // Account hold and pause; without this they look like no subscription at all.
                .includeSuspendedSubscriptions(true)
                .build()
        val reply = CompletableDeferred<PlayReply<List<PurchaseSnapshot>>>()
        client.queryPurchasesAsync(params) { result, purchases ->
            reply.complete(PlayReply(result.responseCode, purchases.map { it.toSnapshot() }))
        }
        return reply.await()
    }

    override suspend fun acknowledge(purchaseToken: String): Int {
        val connected = connect()
        if (connected != BillingResponseCode.OK) return connected
        val reply = CompletableDeferred<Int>()
        client.acknowledgePurchase(
            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchaseToken).build(),
        ) { result -> reply.complete(result.responseCode) }
        return reply.await()
    }

    override suspend fun launchPurchase(
        product: ProductSnapshot,
        offer: OfferSnapshot,
    ): Int =
        withContext(Dispatchers.Main.immediate) {
            val details = product.handle as? ProductDetails
            val activity = currentActivity()
            if (details == null || activity == null) {
                BillingResponseCode.ERROR
            } else {
                val item =
                    BillingFlowParams.ProductDetailsParams
                        .newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offer.offerToken)
                        .build()
                val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build()
                client.launchBillingFlow(activity, params).responseCode
            }
        }

    private fun ProductDetails.toSnapshot() =
        ProductSnapshot(
            offers =
                subscriptionOfferDetails.orEmpty().map { offer ->
                    OfferSnapshot(
                        basePlanId = offer.basePlanId,
                        offerId = offer.offerId,
                        offerToken = offer.offerToken,
                        phases =
                            offer.pricingPhases.pricingPhaseList.map {
                                PricingPhaseSnapshot(it.formattedPrice, it.priceAmountMicros, it.billingPeriod, it.billingCycleCount)
                            },
                    )
                },
            handle = this,
        )

    private fun Purchase.toSnapshot() =
        PurchaseSnapshot(
            products = products,
            state =
                when (purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> PurchaseState.PURCHASED
                    Purchase.PurchaseState.PENDING -> PurchaseState.PENDING
                    else -> PurchaseState.UNKNOWN
                },
            suspended = isSuspended,
            acknowledged = isAcknowledged,
            purchaseTimeMs = purchaseTime,
            token = purchaseToken,
        )
}
