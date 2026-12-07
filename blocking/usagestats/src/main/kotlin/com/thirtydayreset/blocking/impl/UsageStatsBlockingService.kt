package com.thirtydayreset.blocking.impl

import androidx.lifecycle.LifecycleService

/**
 * Fallback engine, used only if Play rejects the Accessibility declaration (ADR-0002).
 *
 * TODO(fallback): implement
 *  - startForeground() with a low-importance notification (type specialUse)
 *  - poll UsageStatsManager.queryEvents() every ~500 ms while the screen is on; take the
 *    package of the latest ACTIVITY_RESUMED event; read nothing else from the events
 *  - BlockDecider.decide(...) -> on Block: add a full-screen overlay (TYPE_APPLICATION_OVERLAY)
 *    and start BlockActivity via BlockingHost.blockScreenLauncher
 *  - stop polling while the screen is off (battery)
 */
class UsageStatsBlockingService : LifecycleService()
