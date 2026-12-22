package com.thirtydayreset.app.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/*
 * Pure mapping from what Play reports to the app's subscription types.
 *
 * What the client library does not report, and what happens instead:
 * - No expiry or renewal date: `Active.renewsAt` is null.
 * - No base plan on a purchase: the plan is known only for a purchase this device started.
 * - No trial flag: `Trial` is reported only for a purchase this device started with a free-trial
 *   offer, ending one offer period after Play's purchase time. Elsewhere a trial reads as `Active`.
 * - No grace-period flag: Play returns such a purchase like any active one, so it reads as `Active`
 *   (access continues, which is correct) and `GracePeriod` is never reported.
 * - `isSuspended` covers both account hold and a paused subscription: both read as `OnHold`.
 * - A cancelled subscription is returned until its paid time ends and reads as `Active`.
 */

/** What is remembered between launches. No purchase token and no order ID. */
data class Entitlement(
    val standing: Standing = Standing.NONE,
    val plan: Plan? = null,
    /** Tells a remembered [plan] and [trialEndsAtMs] apart from those of a later purchase. */
    val purchaseTimeMs: Long? = null,
    val trialEndsAtMs: Long? = null,
    /** A subscription was owned before, so an empty answer means it ended. */
    val hadSubscription: Boolean = false,
) {
    enum class Standing { NONE, PENDING, ACTIVE, ON_HOLD, EXPIRED }
}

/** The purchase this device started and has not seen completed yet. */
data class LaunchRecord(
    val plan: Plan,
    /** ISO-8601 length of the free trial in the offer that was launched, or null without one. */
    val trialPeriod: String?,
)

fun Entitlement.toStatus(now: Instant): SubscriptionStatus =
    when (standing) {
        Entitlement.Standing.NONE -> SubscriptionStatus.None
        Entitlement.Standing.PENDING -> SubscriptionStatus.Pending
        Entitlement.Standing.ON_HOLD -> SubscriptionStatus.OnHold(plan)
        Entitlement.Standing.EXPIRED -> SubscriptionStatus.Expired
        Entitlement.Standing.ACTIVE -> {
            val trialEnd = trialEndsAtMs?.let(Instant::ofEpochMilli)
            if (plan != null && trialEnd != null && now < trialEnd) {
                SubscriptionStatus.Trial(plan, trialEnd)
            } else {
                SubscriptionStatus.Active(plan, renewsAt = null)
            }
        }
    }

/** The entitlement after a successful `queryPurchasesAsync`. Only this may remove access. */
fun entitlementAfterQuery(
    previous: Entitlement,
    purchases: List<PurchaseSnapshot>,
    launch: LaunchRecord?,
): Entitlement {
    val owned = purchases.filter { it.state == PurchaseState.PURCHASED }
    val current = owned.firstOrNull { !it.suspended } ?: owned.firstOrNull()
    return when {
        current != null -> {
            val standing = if (current.suspended) Entitlement.Standing.ON_HOLD else Entitlement.Standing.ACTIVE
            val known = previous.takeIf { it.purchaseTimeMs == current.purchaseTimeMs && it.plan != null }
            Entitlement(
                standing = standing,
                plan = known?.plan ?: launch?.plan,
                purchaseTimeMs = current.purchaseTimeMs,
                trialEndsAtMs =
                    if (known != null) {
                        known.trialEndsAtMs
                    } else {
                        launch?.trialPeriod?.let { trialEndMs(current.purchaseTimeMs, it) }
                    },
                hadSubscription = true,
            )
        }
        purchases.any { it.state == PurchaseState.PENDING } ->
            Entitlement(Entitlement.Standing.PENDING, hadSubscription = previous.hadSubscription)
        // A purchase in a state this version does not know: change nothing.
        purchases.isNotEmpty() -> previous
        previous.hadSubscription -> Entitlement(Entitlement.Standing.EXPIRED, hadSubscription = true)
        else -> Entitlement()
    }
}

/**
 * The entitlement after a `PurchasesUpdatedListener` callback. It lists only what changed, so it
 * can grant access or record a pending purchase but never take access away.
 */
fun entitlementAfterUpdate(
    previous: Entitlement,
    purchases: List<PurchaseSnapshot>,
    launch: LaunchRecord?,
): Entitlement {
    if (purchases.isEmpty()) return previous
    val next = entitlementAfterQuery(previous, purchases, launch)
    val losesAccess = previous.standing == Entitlement.Standing.ACTIVE && next.standing != Entitlement.Standing.ACTIVE
    return if (losesAccess) previous else next
}

/** What a listener callback says about the purchase that is running. */
sealed interface UpdateOutcome {
    data class Finished(
        val result: PurchaseResult,
    ) : UpdateOutcome

    /** The callback alone does not tell: ask Play what is owned. */
    data object AlreadyOwned : UpdateOutcome
}

fun updateOutcome(
    code: Int,
    purchases: List<PurchaseSnapshot>,
): UpdateOutcome =
    when (code) {
        BillingResponseCode.OK ->
            when {
                purchases.any { it.state == PurchaseState.PURCHASED && !it.suspended } ->
                    UpdateOutcome.Finished(PurchaseResult.SUCCESS)
                purchases.any { it.state == PurchaseState.PENDING } -> UpdateOutcome.Finished(PurchaseResult.PENDING)
                else -> UpdateOutcome.AlreadyOwned
            }
        BillingResponseCode.ITEM_ALREADY_OWNED -> UpdateOutcome.AlreadyOwned
        else -> UpdateOutcome.Finished(failureResult(code))
    }

fun failureResult(code: Int): PurchaseResult =
    if (code == BillingResponseCode.USER_CANCELED) PurchaseResult.CANCELLED else PurchaseResult.UNAVAILABLE

/**
 * The offer to sell for [plan]: the yearly free trial when Play returns one (it only returns offers
 * this person is eligible for), otherwise the base plan itself. Monthly never takes an offer.
 */
fun offerFor(
    offers: List<OfferSnapshot>,
    plan: Plan,
): OfferSnapshot? =
    when (plan) {
        Plan.YEARLY -> {
            val yearly = offers.filter { it.basePlanId == SubscriptionConfig.YEARLY_BASE_PLAN_ID }
            yearly.firstOrNull { it.trialPhase != null } ?: yearly.firstOrNull { it.offerId == null }
        }
        Plan.MONTHLY -> offers.firstOrNull { it.basePlanId == SubscriptionConfig.MONTHLY_BASE_PLAN_ID && it.offerId == null }
    }

private val OfferSnapshot.trialPhase: PricingPhaseSnapshot?
    get() = phases.firstOrNull { it.priceMicros == 0L }

/** The whole length of the free phase as an ISO-8601 period, or null without one. */
val OfferSnapshot.trialPeriod: String?
    get() {
        val phase = trialPhase ?: return null
        val period = parsePeriod(phase.billingPeriod) ?: return null
        return period.multipliedBy(phase.billingCycleCount.coerceAtLeast(1)).toString()
    }

/** The catalog the paywall shows, with the trial length counted from [today]. */
fun catalogFrom(
    product: ProductSnapshot?,
    today: LocalDate,
): Catalog {
    val offers = product?.offers.orEmpty()
    val yearly = offerFor(offers, Plan.YEARLY)
    val monthly = offerFor(offers, Plan.MONTHLY)
    // The last paid phase is the price that keeps recurring.
    val yearlyPrice = yearly?.phases?.lastOrNull { it.priceMicros > 0 }?.formattedPrice
    val monthlyPrice = monthly?.phases?.lastOrNull { it.priceMicros > 0 }?.formattedPrice
    if (yearlyPrice == null || monthlyPrice == null) return Catalog.Unavailable
    val trialDays =
        yearly.trialPeriod?.let { ChronoUnit.DAYS.between(today, today.plus(Period.parse(it))).toInt() }
    return Catalog.Loaded(
        yearly = PlanOffer(Plan.YEARLY, yearlyPrice),
        monthly = PlanOffer(Plan.MONTHLY, monthlyPrice),
        trialDays = trialDays,
    )
}

private fun parsePeriod(iso: String): Period? =
    try {
        Period.parse(iso)
    } catch (_: DateTimeParseException) {
        null
    }

private fun trialEndMs(
    purchaseTimeMs: Long,
    period: String,
): Long? =
    parsePeriod(period)?.let {
        Instant
            .ofEpochMilli(purchaseTimeMs)
            .atZone(ZoneOffset.UTC)
            .plus(it)
            .toInstant()
            .toEpochMilli()
    }
