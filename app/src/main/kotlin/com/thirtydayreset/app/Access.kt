package com.thirtydayreset.app

import com.thirtydayreset.app.billing.SubscriptionStatus
import com.thirtydayreset.app.billing.hasAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Whether blocking and the sticker unlock may run. False means letters-only mode (screens.md PW-03),
 * where friend groups see "Paused". A build without Play Billing always has access, whatever the status says.
 */
internal fun hasAccess(
    billingEnabled: Boolean,
    status: SubscriptionStatus,
): Boolean = !billingEnabled || status.hasAccess

/** [hasAccess] as it changes. The first value comes from the status known right now, so nothing flickers at startup. */
internal fun accessState(
    billingEnabled: Boolean,
    status: StateFlow<SubscriptionStatus>,
    scope: CoroutineScope,
): StateFlow<Boolean> =
    if (billingEnabled) {
        status
            .map { hasAccess(billingEnabled, it) }
            .stateIn(scope, SharingStarted.Eagerly, hasAccess(billingEnabled, status.value))
    } else {
        MutableStateFlow(true).asStateFlow()
    }
