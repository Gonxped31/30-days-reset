package com.thirtydayreset.app.feature.paywall

import com.thirtydayreset.app.billing.Plan

/** The prices on the two plan cards. Always the strings Google Play gave: nothing here is hard-coded. */
sealed interface PaywallPrices {
    data object Loading : PaywallPrices

    /** Offline or billing unavailable: the cards show "–". */
    data object Unavailable : PaywallPrices

    data class Loaded(
        val yearly: String,
        val monthly: String,
    ) : PaywallPrices
}

/** The banner that replaces the intro line, if any. Pending wins: a purchase is already under way. */
enum class PaywallBanner { OFFLINE, PAYMENT_PENDING }

/** What the primary button says and does. */
sealed interface PaywallPrimary {
    /** Prices still loading: disabled, with a spinner. */
    data object Loading : PaywallPrimary

    data class StartTrial(
        val days: Int,
    ) : PaywallPrimary

    data class Subscribe(
        val plan: Plan,
        val price: String,
    ) : PaywallPrimary

    data object TryAgain : PaywallPrimary

    data object BackToApp : PaywallPrimary
}

/**
 * PW-01. [trialDays] is null when this person used the trial before; while prices load it is the
 * configured trial length, so the title does not jump. [busy] is true while the Play sheet or a
 * restore is running.
 */
data class PaywallUiState(
    val selected: Plan = Plan.YEARLY,
    val prices: PaywallPrices = PaywallPrices.Loading,
    val trialDays: Int? = null,
    val paymentPending: Boolean = false,
    val busy: Boolean = false,
) {
    val banner: PaywallBanner?
        get() =
            when {
                paymentPending -> PaywallBanner.PAYMENT_PENDING
                prices == PaywallPrices.Unavailable -> PaywallBanner.OFFLINE
                else -> null
            }

    /** True when the selected plan starts with a free trial (only yearly has one). */
    val trialApplies: Boolean get() = selected == Plan.YEARLY && trialDays != null

    val primary: PaywallPrimary
        get() {
            val loaded = prices as? PaywallPrices.Loaded
            return when {
                paymentPending -> PaywallPrimary.BackToApp
                prices == PaywallPrices.Loading -> PaywallPrimary.Loading
                loaded == null -> PaywallPrimary.TryAgain
                trialApplies -> PaywallPrimary.StartTrial(checkNotNull(trialDays))
                else -> PaywallPrimary.Subscribe(selected, if (selected == Plan.YEARLY) loaded.yearly else loaded.monthly)
            }
        }
}

sealed interface PaywallEvent {
    data class SelectPlan(
        val plan: Plan,
    ) : PaywallEvent

    data object PrimaryClicked : PaywallEvent

    data object RestoreClicked : PaywallEvent

    data object Close : PaywallEvent

    /** Navigation, handled by the route. */
    data object OpenTerms : PaywallEvent

    data object OpenPrivacy : PaywallEvent
}

/** One-shot. */
sealed interface PaywallEffect {
    /** The paywall is done (subscribed, restored, "Back to the app" or closed). */
    data object Leave : PaywallEffect

    /** "Restore purchase" reached Google Play and found nothing. */
    data object NothingToRestore : PaywallEffect
}
