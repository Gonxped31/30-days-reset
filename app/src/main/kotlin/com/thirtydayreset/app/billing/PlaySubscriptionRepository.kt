package com.thirtydayreset.app.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate

/**
 * [SubscriptionRepository] on Google Play Billing, without a server (ADR-0008). PlayMapping.kt says
 * how Play's answers become a [SubscriptionStatus] and what cannot be known on the device.
 *
 * [status] starts from the last known entitlement. A failed or timed-out query leaves it alone.
 */
class PlaySubscriptionRepository(
    private val gateway: BillingGateway,
    private val store: EntitlementStore,
    private val scope: CoroutineScope,
    private val now: () -> Instant = { Instant.now() },
    private val today: () -> LocalDate = { LocalDate.now() },
) : SubscriptionRepository {
    /** One call to [purchase]. */
    private class Flight {
        val result = CompletableDeferred<PurchaseResult>()

        /** The sheet was opened, so callbacks and resumes are about this purchase. */
        var launched = false
    }

    private val lock = Any()
    private val refreshMutex = Mutex()

    // Guarded by lock.
    private var flight: Flight? = null
    private var updateCount = 0L
    private var abandonCheck: Job? = null

    private val _status = MutableStateFlow(store.entitlement.toStatus(now()))
    override val status: StateFlow<SubscriptionStatus> = _status.asStateFlow()

    private val _catalog = MutableStateFlow<Catalog>(Catalog.Loading)
    override val catalog: StateFlow<Catalog> = _catalog.asStateFlow()

    init {
        gateway.setPurchasesListener(::onPurchasesUpdated)
    }

    /** Re-reads what is owned, in the background. Run on app start; [onResume] does it too. */
    fun refreshPurchases() {
        scope.launch { queryPurchases() }
    }

    /**
     * The app is in front again. If a purchase sheet was open and Play has not reported back shortly
     * after, the sheet is gone: answer from what Play says is owned.
     */
    fun onResume() {
        refreshPurchases()
        synchronized(lock) {
            val open = flight?.takeIf { it.launched } ?: return
            abandonCheck?.cancel()
            abandonCheck =
                scope.launch {
                    delay(RESUME_GRACE_MS)
                    open.result.complete(resultFromOwned(ifNothing = PurchaseResult.CANCELLED))
                }
        }
    }

    fun onPause() {
        synchronized(lock) { abandonCheck?.cancel() }
    }

    override suspend fun refreshCatalog() {
        _catalog.value = Catalog.Loading
        _catalog.value = catalogFrom(queryProduct(), today())
    }

    override suspend fun purchase(plan: Plan): PurchaseResult {
        val mine = Flight()
        synchronized(lock) {
            // A second tap while a sheet is opening or open does nothing.
            if (flight != null) return PurchaseResult.CANCELLED
            flight = mine
        }
        try {
            // Offer tokens go stale, so the product is read again for every purchase.
            val product = queryProduct() ?: return PurchaseResult.UNAVAILABLE
            val offer = offerFor(product.offers, plan) ?: return PurchaseResult.UNAVAILABLE
            store.launch = LaunchRecord(plan, offer.trialPeriod)
            synchronized(lock) { mine.launched = true }
            val code = guarded { gateway.launchPurchase(product, offer) } ?: BillingResponseCode.ERROR
            return when (code) {
                BillingResponseCode.OK ->
                    withTimeoutOrNull(PURCHASE_TIMEOUT_MS) { mine.result.await() }
                        ?: resultFromOwned(ifNothing = PurchaseResult.CANCELLED)
                BillingResponseCode.ITEM_ALREADY_OWNED -> alreadyOwned()
                else -> {
                    store.launch = null
                    failureResult(code)
                }
            }
        } finally {
            synchronized(lock) {
                abandonCheck?.cancel()
                flight = null
            }
        }
    }

    override suspend fun restore(): RestoreResult =
        when {
            !queryPurchases() -> RestoreResult.UNAVAILABLE
            status.value.hasAccess || status.value is SubscriptionStatus.OnHold -> RestoreResult.RESTORED
            else -> RestoreResult.NOTHING_TO_RESTORE
        }

    /** May arrive twice, late, or for a purchase made outside the app. */
    private fun onPurchasesUpdated(reply: PlayReply<List<PurchaseSnapshot>>) {
        val ours = reply.value.ours()
        val open: Flight?
        synchronized(lock) {
            if (reply.code == BillingResponseCode.OK && ours.isNotEmpty()) {
                updateCount++
                save(entitlementAfterUpdate(store.entitlement, ours, store.launch))
                if (ours.any { it.state == PurchaseState.PURCHASED }) store.launch = null
            }
            open = flight?.takeIf { it.launched && !it.result.isCompleted }
        }
        if (reply.code == BillingResponseCode.OK) scope.launch { acknowledge(ours) }
        if (open == null) return
        when (val outcome = updateOutcome(reply.code, ours)) {
            is UpdateOutcome.Finished -> {
                if (reply.code != BillingResponseCode.OK) store.launch = null
                open.result.complete(outcome.result)
            }
            UpdateOutcome.AlreadyOwned -> scope.launch { open.result.complete(alreadyOwned()) }
        }
    }

    private suspend fun alreadyOwned(): PurchaseResult {
        // Nothing was bought, so what is owned did not come from this attempt.
        store.launch = null
        return resultFromOwned(ifNothing = PurchaseResult.UNAVAILABLE)
    }

    private suspend fun resultFromOwned(ifNothing: PurchaseResult): PurchaseResult =
        when {
            !queryPurchases() -> PurchaseResult.UNAVAILABLE
            status.value.hasAccess -> PurchaseResult.SUCCESS
            status.value == SubscriptionStatus.Pending -> PurchaseResult.PENDING
            else -> ifNothing
        }

    /** Asks Play what is owned and applies it. False when Play could not answer. */
    private suspend fun queryPurchases(): Boolean =
        refreshMutex.withLock {
            val updatesBefore = synchronized(lock) { updateCount }
            val reply = guarded { gateway.queryPurchases() }
            if (reply == null || reply.code != BillingResponseCode.OK) return@withLock false
            val ours = reply.value.ours()
            synchronized(lock) {
                // An empty answer that was overtaken by a purchase callback is out of date.
                if (ours.isNotEmpty() || updateCount == updatesBefore) {
                    save(entitlementAfterQuery(store.entitlement, ours, store.launch))
                    val completed = ours.any { it.state == PurchaseState.PURCHASED }
                    // While a sheet is open, its record is still needed.
                    if (completed || (ours.isEmpty() && flight == null)) store.launch = null
                }
            }
            acknowledge(ours)
            true
        }

    /** Play refunds a purchase that stays unacknowledged. A failure is retried on the next query. */
    private suspend fun acknowledge(purchases: List<PurchaseSnapshot>) {
        purchases
            .filter { it.state == PurchaseState.PURCHASED && !it.acknowledged }
            .forEach { purchase -> guarded { gateway.acknowledge(purchase.token) } }
    }

    private suspend fun queryProduct(): ProductSnapshot? =
        guarded { gateway.queryProduct(SubscriptionConfig.PRODUCT_ID) }
            ?.takeIf { it.code == BillingResponseCode.OK }
            ?.value

    private fun save(entitlement: Entitlement) {
        store.entitlement = entitlement
        _status.value = entitlement.toStatus(now())
    }

    private fun List<PurchaseSnapshot>.ours() = filter { SubscriptionConfig.PRODUCT_ID in it.products }

    /** Runs a gateway call with a time limit. Null when it fails or never answers. */
    private suspend fun <T> guarded(call: suspend () -> T): T? =
        try {
            withTimeoutOrNull(CALL_TIMEOUT_MS) { call() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            null
        }

    companion object {
        const val CALL_TIMEOUT_MS = 30_000L
        const val RESUME_GRACE_MS = 3_000L
        const val PURCHASE_TIMEOUT_MS = 15 * 60_000L
    }
}
