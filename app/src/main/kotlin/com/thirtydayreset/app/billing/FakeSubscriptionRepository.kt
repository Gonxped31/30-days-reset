package com.thirtydayreset.app.billing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.Instant

/**
 * A [SubscriptionRepository] that lives in memory, so the paywall and everything that reads the
 * subscription can be built and tested before Play Billing is connected. Nothing is stored: the
 * state is empty again after a restart. A purchase succeeds at once and starts the trial (yearly,
 * while eligible) or an active period.
 *
 * The `next...` properties and [setStatus] let tests and previews script what Play would answer.
 */
class FakeSubscriptionRepository(
    private val now: () -> Instant = { Instant.now() },
    private val trialDays: Int = SubscriptionConfig.TRIAL_DAYS,
    private val yearlyPrice: String = SubscriptionConfig.FAKE_YEARLY_PRICE,
    private val monthlyPrice: String = SubscriptionConfig.FAKE_MONTHLY_PRICE,
    initialStatus: SubscriptionStatus = SubscriptionStatus.None,
) : SubscriptionRepository {
    private val _status = MutableStateFlow(initialStatus)
    override val status: StateFlow<SubscriptionStatus> = _status.asStateFlow()

    private val _catalog = MutableStateFlow<Catalog>(Catalog.Loading)
    override val catalog: StateFlow<Catalog> = _catalog.asStateFlow()

    /** Set to false to answer "Can't reach Google Play" on the next [refreshCatalog] and [purchase]. */
    var billingAvailable: Boolean = true

    /** What the next [purchase] answers. [PurchaseResult.SUCCESS] also moves [status]. */
    var nextPurchaseResult: PurchaseResult = PurchaseResult.SUCCESS

    /** Whether this person already used the trial before. */
    var trialUsedBefore: Boolean = false

    /** A purchase that [restore] finds, or null for none. */
    var restorable: SubscriptionStatus? = null

    fun setStatus(status: SubscriptionStatus) {
        _status.value = status
    }

    override suspend fun refreshCatalog() {
        _catalog.value = Catalog.Loading
        _catalog.value =
            if (billingAvailable) {
                Catalog.Loaded(
                    yearly = PlanOffer(Plan.YEARLY, yearlyPrice),
                    monthly = PlanOffer(Plan.MONTHLY, monthlyPrice),
                    trialDays = trialDays.takeUnless { trialUsedBefore },
                )
            } else {
                Catalog.Unavailable
            }
    }

    override suspend fun purchase(plan: Plan): PurchaseResult {
        if (!billingAvailable) return PurchaseResult.UNAVAILABLE
        val result = nextPurchaseResult
        when (result) {
            PurchaseResult.SUCCESS -> {
                val trial = plan == Plan.YEARLY && !trialUsedBefore
                _status.value =
                    if (trial) {
                        trialUsedBefore = true
                        SubscriptionStatus.Trial(plan, now() + Duration.ofDays(trialDays.toLong()))
                    } else {
                        SubscriptionStatus.Active(plan, now() + if (plan == Plan.YEARLY) YEAR else MONTH)
                    }
            }
            PurchaseResult.PENDING -> _status.value = SubscriptionStatus.Pending
            PurchaseResult.CANCELLED, PurchaseResult.UNAVAILABLE -> Unit
        }
        return result
    }

    override suspend fun restore(): RestoreResult {
        if (!billingAvailable) return RestoreResult.UNAVAILABLE
        val found = restorable ?: return RestoreResult.NOTHING_TO_RESTORE
        _status.value = found
        return RestoreResult.RESTORED
    }

    private companion object {
        val YEAR: Duration = Duration.ofDays(365)
        val MONTH: Duration = Duration.ofDays(30)
    }
}
