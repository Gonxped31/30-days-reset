package com.thirtydayreset.app.billing

import android.content.Context
import androidx.core.content.edit

/** Keeps the last known [Entitlement], so an offline start keeps access (ADR-0008). */
interface EntitlementStore {
    var entitlement: Entitlement
    var launch: LaunchRecord?
}

class SharedPrefsEntitlementStore(
    context: Context,
) : EntitlementStore {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var entitlement: Entitlement
        get() =
            Entitlement(
                standing =
                    Entitlement.Standing.entries.firstOrNull { it.name == prefs.getString(STANDING, null) }
                        ?: Entitlement.Standing.NONE,
                plan = planAt(PLAN),
                purchaseTimeMs = longAt(PURCHASE_TIME),
                trialEndsAtMs = longAt(TRIAL_ENDS_AT),
                hadSubscription = prefs.getBoolean(HAD_SUBSCRIPTION, false),
            )
        set(value) =
            prefs.edit {
                putString(STANDING, value.standing.name)
                putString(PLAN, value.plan?.name)
                value.purchaseTimeMs?.let { putLong(PURCHASE_TIME, it) } ?: remove(PURCHASE_TIME)
                value.trialEndsAtMs?.let { putLong(TRIAL_ENDS_AT, it) } ?: remove(TRIAL_ENDS_AT)
                putBoolean(HAD_SUBSCRIPTION, value.hadSubscription)
            }

    override var launch: LaunchRecord?
        get() = planAt(LAUNCH_PLAN)?.let { LaunchRecord(it, prefs.getString(LAUNCH_TRIAL, null)) }
        set(value) =
            prefs.edit {
                putString(LAUNCH_PLAN, value?.plan?.name)
                putString(LAUNCH_TRIAL, value?.trialPeriod)
            }

    private fun planAt(key: String): Plan? = Plan.entries.firstOrNull { it.name == prefs.getString(key, null) }

    private fun longAt(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0) else null

    companion object {
        /** Also removed by "Delete my data"; the next query to Play restores a running subscription. */
        const val FILE = "subscription"

        private const val STANDING = "standing"
        private const val PLAN = "plan"
        private const val PURCHASE_TIME = "purchase_time"
        private const val TRIAL_ENDS_AT = "trial_ends_at"
        private const val HAD_SUBSCRIPTION = "had_subscription"
        private const val LAUNCH_PLAN = "launch_plan"
        private const val LAUNCH_TRIAL = "launch_trial"
    }
}
