package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.billing.Catalog
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.RestoreResult
import com.thirtydayreset.app.billing.SubscriptionRepository
import com.thirtydayreset.app.billing.SubscriptionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ST-06. */
internal data class SubscriptionUiState(
    val plan: Plan? = null,
    /** Play's formatted price of [plan]. Null while loading, offline or when the plan is unknown. */
    val price: String? = null,
    val text: PlanText = PlanText.Unknown,
    val paymentProblem: Boolean = false,
    /** The last "Restore purchase" could not reach Google Play. */
    val restoreUnavailable: Boolean = false,
)

internal fun subscriptionUiState(
    status: SubscriptionStatus,
    catalog: Catalog,
    restoreUnavailable: Boolean = false,
): SubscriptionUiState {
    val plan = status.knownPlan
    val offers = catalog as? Catalog.Loaded
    return SubscriptionUiState(
        plan = plan,
        price =
            when (plan) {
                Plan.YEARLY -> offers?.yearly?.price
                Plan.MONTHLY -> offers?.monthly?.price
                null -> null
            },
        text = status.planText(),
        paymentProblem = status.hasPaymentProblem,
        restoreUnavailable = restoreUnavailable,
    )
}

internal class SubscriptionViewModel(
    private val subscription: SubscriptionRepository,
) : ViewModel() {
    private var restoring = false
    private val restoreUnavailable = MutableStateFlow(false)

    val state: StateFlow<SubscriptionUiState> =
        combine(subscription.status, subscription.catalog, restoreUnavailable, ::subscriptionUiState)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                subscriptionUiState(subscription.status.value, subscription.catalog.value),
            )

    init {
        viewModelScope.launch { subscription.refreshCatalog() }
    }

    fun restore() {
        if (restoring) return
        restoring = true
        restoreUnavailable.value = false
        viewModelScope.launch {
            try {
                when (subscription.restore()) {
                    // The new status arrives through the repository.
                    RestoreResult.RESTORED -> Unit
                    // TODO(design): screens.md gives no copy for "nothing to restore", so it stays silent.
                    RestoreResult.NOTHING_TO_RESTORE -> Unit
                    RestoreResult.UNAVAILABLE -> {
                        restoreUnavailable.value = true
                        subscription.refreshCatalog()
                    }
                }
            } finally {
                restoring = false
            }
        }
    }
}
