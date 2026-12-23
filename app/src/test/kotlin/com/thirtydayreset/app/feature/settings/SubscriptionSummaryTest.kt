package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.app.billing.Catalog
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.PlanOffer
import com.thirtydayreset.app.billing.SubscriptionStatus
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

private val Date: Instant = Instant.parse("2027-01-09T12:00:00Z")

private val Loaded =
    Catalog.Loaded(
        yearly = PlanOffer(Plan.YEARLY, "Y-PRICE"),
        monthly = PlanOffer(Plan.MONTHLY, "M-PRICE"),
        trialDays = 7,
    )

/** One status with what the row says, where it leads and what ST-06 shows for it. */
private data class Case(
    val status: SubscriptionStatus,
    val text: PlanText,
    val destination: PlanDestination,
    val plan: Plan? = null,
    val price: String? = null,
    val paymentProblem: Boolean = false,
)

private val Cases =
    listOf(
        Case(SubscriptionStatus.None, PlanText.NotSubscribed, PlanDestination.PAYWALL),
        Case(SubscriptionStatus.Expired, PlanText.NotSubscribed, PlanDestination.PAYWALL),
        Case(SubscriptionStatus.Pending, PlanText.Pending, PlanDestination.PAYWALL),
        Case(
            SubscriptionStatus.Trial(Plan.YEARLY, Date),
            PlanText.TrialEnds(Date),
            PlanDestination.DETAILS,
            Plan.YEARLY,
            "Y-PRICE",
        ),
        Case(
            SubscriptionStatus.Active(Plan.YEARLY, null),
            PlanText.PlanName(Plan.YEARLY),
            PlanDestination.DETAILS,
            Plan.YEARLY,
            "Y-PRICE",
        ),
        Case(
            SubscriptionStatus.Active(Plan.MONTHLY, Date),
            PlanText.Renews(Plan.MONTHLY, Date),
            PlanDestination.DETAILS,
            Plan.MONTHLY,
            "M-PRICE",
        ),
        Case(SubscriptionStatus.Active(null, null), PlanText.Subscribed, PlanDestination.DETAILS),
        Case(SubscriptionStatus.Active(null, Date), PlanText.Subscribed, PlanDestination.DETAILS),
        Case(
            SubscriptionStatus.GracePeriod(Plan.MONTHLY),
            PlanText.PlanName(Plan.MONTHLY),
            PlanDestination.DETAILS,
            Plan.MONTHLY,
            "M-PRICE",
            paymentProblem = true,
        ),
        Case(SubscriptionStatus.GracePeriod(null), PlanText.Unknown, PlanDestination.DETAILS, paymentProblem = true),
        Case(
            SubscriptionStatus.OnHold(Plan.YEARLY),
            PlanText.PlanName(Plan.YEARLY),
            PlanDestination.DETAILS,
            Plan.YEARLY,
            "Y-PRICE",
            paymentProblem = true,
        ),
        Case(SubscriptionStatus.OnHold(null), PlanText.Unknown, PlanDestination.DETAILS, paymentProblem = true),
    )

class SubscriptionSummaryTest {
    @Test
    fun `the Plan row's text and destination for every status`() {
        Cases.forEach { case ->
            assertEquals(PlanSummary(case.text, case.destination), case.status.planSummary(), case.status.toString())
        }
    }

    @Test
    fun `ST-06 shows the price of a known plan once the catalog is loaded`() {
        Cases.forEach { case ->
            assertEquals(
                SubscriptionUiState(case.plan, case.price, case.text, case.paymentProblem, case.status is SubscriptionStatus.OnHold),
                subscriptionUiState(case.status, Loaded),
                case.status.toString(),
            )
        }
    }

    @Test
    fun `ST-06 leaves the price out while the catalog is loading or unavailable`() {
        listOf(Catalog.Loading, Catalog.Unavailable).forEach { catalog ->
            Cases.forEach { case ->
                assertEquals(
                    SubscriptionUiState(case.plan, null, case.text, case.paymentProblem, case.status is SubscriptionStatus.OnHold),
                    subscriptionUiState(case.status, catalog),
                    "${case.status} $catalog",
                )
            }
        }
    }

    @Test
    fun `the Play link names the product and the app`() {
        assertEquals(
            "https://play.google.com/store/account/subscriptions?sku=reset_premium&package=com.example.app",
            manageSubscriptionUrl("com.example.app"),
        )
    }
}
