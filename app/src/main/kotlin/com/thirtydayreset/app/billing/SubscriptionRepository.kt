package com.thirtydayreset.app.billing

import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/** The two base plans of the one subscription product (product spec, Payments). */
enum class Plan { YEARLY, MONTHLY }

/** Where the person stands with the subscription. Google Play stays the source of truth. */
sealed interface SubscriptionStatus {
    /** Never subscribed, or the paywall was closed without starting anything. */
    data object None : SubscriptionStatus

    /** A purchase is waiting for Google Play to confirm it (for example a cash payment). */
    data object Pending : SubscriptionStatus

    /** The free trial of the yearly plan is running. */
    data class Trial(
        val plan: Plan,
        val endsAt: Instant,
    ) : SubscriptionStatus

    /**
     * A paid (or trial) period the person has access to, including one that was cancelled and has not
     * run out yet. [plan] is null when this device cannot know it, and [renewsAt] is null because the
     * Play Billing client reports no expiry or renewal date.
     */
    data class Active(
        val plan: Plan?,
        val renewsAt: Instant?,
    ) : SubscriptionStatus

    /** Play's grace period: the payment failed, access continues while Play retries. */
    data class GracePeriod(
        val plan: Plan?,
    ) : SubscriptionStatus

    /** Play's account hold: the payment failed and access is paused. */
    data class OnHold(
        val plan: Plan?,
    ) : SubscriptionStatus

    /** The subscription ended or was cancelled and its paid time is over. */
    data object Expired : SubscriptionStatus
}

/** Whether blocking and the sticker unlock may run. Letters, check-ins and the Friends tab never depend on this. */
val SubscriptionStatus.hasAccess: Boolean
    get() =
        when (this) {
            is SubscriptionStatus.Trial, is SubscriptionStatus.Active, is SubscriptionStatus.GracePeriod -> true
            SubscriptionStatus.None, SubscriptionStatus.Pending, is SubscriptionStatus.OnHold, SubscriptionStatus.Expired -> false
        }

/** A plan as Google Play sells it. [price] is the formatted string from Play (`ProductDetails`), never built by us. */
data class PlanOffer(
    val plan: Plan,
    val price: String,
)

/** The prices and offers the paywall shows. */
sealed interface Catalog {
    data object Loading : Catalog

    /** Offline, or Play Billing is not available. */
    data object Unavailable : Catalog

    /**
     * [trialDays] is the length of the yearly plan's free trial, or null when this person already used
     * it (not eligible). It comes from the Play offer, so it can change without an app update.
     */
    data class Loaded(
        val yearly: PlanOffer,
        val monthly: PlanOffer,
        val trialDays: Int?,
    ) : Catalog
}

enum class PurchaseResult {
    /** Purchased. [SubscriptionRepository.status] has moved to a trial or active state. */
    SUCCESS,

    /** Play accepted it but has not confirmed payment yet. */
    PENDING,

    /** The person closed the Play sheet. Not an error. */
    CANCELLED,

    /** Play Billing could not be reached. */
    UNAVAILABLE,
}

enum class RestoreResult {
    RESTORED,
    NOTHING_TO_RESTORE,
    UNAVAILABLE,
}

/**
 * Subscription state and purchase calls. There is no server (ADR-0008): [PlaySubscriptionRepository]
 * answers from `queryProductDetailsAsync` and `queryPurchasesAsync` and keeps [status] current from
 * `PurchasesUpdatedListener`. This interface stays free of Android types.
 * [FakeSubscriptionRepository] stands in while `BuildConfig.PLAY_BILLING_ENABLED` is off.
 */
interface SubscriptionRepository {
    val status: StateFlow<SubscriptionStatus>

    val catalog: StateFlow<Catalog>

    /** Loads the prices again (also the "Try again" button). Updates [catalog]. */
    suspend fun refreshCatalog()

    /** Opens the Play purchase sheet for [plan]. */
    suspend fun purchase(plan: Plan): PurchaseResult

    /** Asks Play for existing purchases ("Restore purchase"). Updates [status] when one is found. */
    suspend fun restore(): RestoreResult
}
