package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.SubscriptionStatus
import java.time.Instant

/** What can truthfully be said about the subscription, on ST-01's Plan row and ST-06's card. */
internal sealed interface PlanText {
    data class TrialEnds(
        val endsAt: Instant,
    ) : PlanText

    /** Only when both the plan and the date are known. */
    data class Renews(
        val plan: Plan,
        val at: Instant,
    ) : PlanText

    data class PlanName(
        val plan: Plan,
    ) : PlanText

    data object NotSubscribed : PlanText

    data object Pending : PlanText

    /** Active, but Google Play doesn't say yearly or monthly. */
    data object Subscribed : PlanText

    /** Subscribed, but this device knows neither the plan nor a date, so nothing is said. */
    data object Unknown : PlanText
}

/** Where tapping the Plan row leads. */
internal enum class PlanDestination { PAYWALL, DETAILS }

/** ST-01's Plan row. */
internal data class PlanSummary(
    val text: PlanText,
    val destination: PlanDestination,
)

/** The plan, or null when there is no subscription or this device cannot know it. */
internal val SubscriptionStatus.knownPlan: Plan?
    get() =
        when (this) {
            is SubscriptionStatus.Trial -> plan
            is SubscriptionStatus.Active -> plan
            is SubscriptionStatus.GracePeriod -> plan
            is SubscriptionStatus.OnHold -> plan
            SubscriptionStatus.None, SubscriptionStatus.Pending, SubscriptionStatus.Expired -> null
        }

internal val SubscriptionStatus.hasPaymentProblem: Boolean
    get() = this is SubscriptionStatus.GracePeriod || this is SubscriptionStatus.OnHold

internal fun SubscriptionStatus.planText(): PlanText =
    when (this) {
        is SubscriptionStatus.Trial -> PlanText.TrialEnds(endsAt)
        is SubscriptionStatus.Active -> {
            val plan = plan
            val date = renewsAt
            when {
                plan == null -> PlanText.Subscribed
                date == null -> PlanText.PlanName(plan)
                else -> PlanText.Renews(plan, date)
            }
        }
        is SubscriptionStatus.GracePeriod, is SubscriptionStatus.OnHold ->
            knownPlan?.let { PlanText.PlanName(it) } ?: PlanText.Unknown
        SubscriptionStatus.None, SubscriptionStatus.Expired -> PlanText.NotSubscribed
        SubscriptionStatus.Pending -> PlanText.Pending
    }

internal fun SubscriptionStatus.planSummary(): PlanSummary =
    PlanSummary(
        text = planText(),
        destination =
            when (this) {
                SubscriptionStatus.None, SubscriptionStatus.Expired, SubscriptionStatus.Pending -> PlanDestination.PAYWALL
                is SubscriptionStatus.Trial,
                is SubscriptionStatus.Active,
                is SubscriptionStatus.GracePeriod,
                is SubscriptionStatus.OnHold,
                -> PlanDestination.DETAILS
            },
    )
