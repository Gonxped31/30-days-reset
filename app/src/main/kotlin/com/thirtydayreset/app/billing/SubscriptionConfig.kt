package com.thirtydayreset.app.billing

/**
 * The subscription numbers that are still the owner's to settle, in one place. Copy never contains
 * them: screens read the trial length from the catalog and the price from Play. The trial length and
 * prices here feed [FakeSubscriptionRepository] only; [PlaySubscriptionRepository] reads the real offer.
 *
 * The current values are the ones in docs/product-spec.md (Payments). Change them here if the
 * decision changes.
 */
object SubscriptionConfig {
    /** The one subscription product in Play Console (ADR-0008). */
    const val PRODUCT_ID = "reset_premium"

    /** Base plan with the free-trial offer. */
    const val YEARLY_BASE_PLAN_ID = "yearly"

    /** Base plan without a trial. */
    const val MONTHLY_BASE_PLAN_ID = "monthly"

    /** Free trial of the yearly plan, in days. */
    const val TRIAL_DAYS = 7

    /** The trial-ending reminder goes out this many days before the trial ends (PW-02: "ends in 2 days"). */
    const val REMINDER_DAYS_BEFORE_END = 2

    /** Placeholder prices for the fake. Real prices always come from Play. */
    const val FAKE_YEARLY_PRICE = "\$29.99"
    const val FAKE_MONTHLY_PRICE = "\$7.99"

    /** The trial day on which the reminder goes out (PW-01 timeline "Day 5"). */
    fun reminderDay(trialDays: Int): Int = (trialDays - REMINDER_DAYS_BEFORE_END).coerceAtLeast(1)
}
