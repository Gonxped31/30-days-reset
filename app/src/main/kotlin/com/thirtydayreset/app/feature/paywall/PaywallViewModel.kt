package com.thirtydayreset.app.feature.paywall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.billing.Catalog
import com.thirtydayreset.app.billing.Plan
import com.thirtydayreset.app.billing.PurchaseResult
import com.thirtydayreset.app.billing.RestoreResult
import com.thirtydayreset.app.billing.SubscriptionConfig
import com.thirtydayreset.app.billing.SubscriptionRepository
import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.app.vmFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * PW-01. Prices and trial length come from [subscription]'s catalog and nothing else. A closed
 * paywall, a cancelled Play sheet and "Nothing to restore" change no subscription state: closing
 * leads to letters-only mode simply because no subscription exists.
 */
class PaywallViewModel(
    private val subscription: SubscriptionRepository,
    private val defaultTrialDays: Int = SubscriptionConfig.TRIAL_DAYS,
) : ViewModel() {
    private val selected = MutableStateFlow(Plan.YEARLY)
    private val busy = MutableStateFlow(false)
    private val effectChannel = Channel<PaywallEffect>(Channel.BUFFERED)

    val effects: Flow<PaywallEffect> = effectChannel.receiveAsFlow()

    val state: StateFlow<PaywallUiState> =
        combine(subscription.catalog, subscription.status, selected, busy) { catalog, status, plan, working ->
            PaywallUiState(
                selected = plan,
                prices =
                    when (catalog) {
                        Catalog.Loading -> PaywallPrices.Loading
                        Catalog.Unavailable -> PaywallPrices.Unavailable
                        is Catalog.Loaded -> PaywallPrices.Loaded(catalog.yearly.price, catalog.monthly.price)
                    },
                trialDays = if (catalog is Catalog.Loaded) catalog.trialDays else defaultTrialDays,
                paymentPending = status == SubscriptionStatus.Pending,
                busy = working,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PaywallUiState(trialDays = defaultTrialDays))

    init {
        viewModelScope.launch { subscription.refreshCatalog() }
    }

    fun onEvent(event: PaywallEvent) {
        when (event) {
            is PaywallEvent.SelectPlan -> if (!busy.value) selected.value = event.plan
            PaywallEvent.PrimaryClicked -> onPrimary()
            PaywallEvent.RestoreClicked -> restore()
            PaywallEvent.Close -> leave()
            // Navigation is handled by the route.
            PaywallEvent.OpenTerms, PaywallEvent.OpenPrivacy -> Unit
        }
    }

    private fun onPrimary() {
        when (val primary = state.value.primary) {
            PaywallPrimary.Loading -> Unit
            PaywallPrimary.BackToApp -> leave()
            PaywallPrimary.TryAgain -> viewModelScope.launch { subscription.refreshCatalog() }
            is PaywallPrimary.StartTrial -> purchase(state.value.selected)
            is PaywallPrimary.Subscribe -> purchase(primary.plan)
        }
    }

    private fun purchase(plan: Plan) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                when (subscription.purchase(plan)) {
                    PurchaseResult.SUCCESS -> leave()
                    // The pending banner and "Back to the app" come from the subscription status.
                    PurchaseResult.PENDING -> Unit
                    // Cancelling the Play sheet is not an error: stay here, say nothing.
                    PurchaseResult.CANCELLED -> Unit
                    PurchaseResult.UNAVAILABLE -> subscription.refreshCatalog()
                }
            } finally {
                busy.update { false }
            }
        }
    }

    private fun restore() {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                when (subscription.restore()) {
                    RestoreResult.RESTORED -> leave()
                    RestoreResult.NOTHING_TO_RESTORE ->
                        // A pending purchase was found, and its banner already says so.
                        if (subscription.status.value != SubscriptionStatus.Pending) {
                            effectChannel.send(PaywallEffect.NothingToRestore)
                        }
                    RestoreResult.UNAVAILABLE -> subscription.refreshCatalog()
                }
            } finally {
                busy.update { false }
            }
        }
    }

    private fun leave() {
        effectChannel.trySend(PaywallEffect.Leave)
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(app: ResetApp): ViewModelProvider.Factory = vmFactory { PaywallViewModel(app.graph.subscriptions) }
    }
}
