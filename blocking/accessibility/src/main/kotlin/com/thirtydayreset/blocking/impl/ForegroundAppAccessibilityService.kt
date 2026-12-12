package com.thirtydayreset.blocking.impl

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.thirtydayreset.blocking.api.BlockDecision
import com.thirtydayreset.blocking.api.BlockingHost
import com.thirtydayreset.blocking.api.ForegroundTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * PRIVACY INVARIANT (enforced by scripts/check-privacy.sh in CI):
 * read `event.packageName` and nothing else. Never touch event.source, event.text,
 * rootInActiveWindow, windows, or AccessibilityNodeInfo. Never log package names
 * outside debug builds. Never perform global actions (back/home) to fight the user.
 */
class ForegroundAppAccessibilityService : AccessibilityService() {
    private val host: BlockingHost get() = application as BlockingHost
    private val handler = Handler(Looper.getMainLooper())
    private var scope: CoroutineScope? = null
    private var tracker: ForegroundTracker? = null
    private val relock = Runnable { onRelockDue() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        tracker = ForegroundTracker(ownPackage = packageName)
        // Whenever the config changes (an unlock starts, the reset ends), schedule the relock check.
        scope =
            CoroutineScope(SupervisorJob() + Dispatchers.Main).also { scope ->
                host.blockConfig.onEach { scheduleRelock() }.launchIn(scope)
            }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val foreground = event.packageName?.toString() ?: return
        val decision = tracker?.onForeground(foreground, host.blockConfig.value, System.currentTimeMillis()) ?: return
        if (decision is BlockDecision.Block) host.blockScreenLauncher.show(decision.packageName, relocked = false)
    }

    private fun scheduleRelock() {
        handler.removeCallbacks(relock)
        val now = System.currentTimeMillis()
        val at = tracker?.nextRelockAtMs(host.blockConfig.value, now) ?: return
        handler.postDelayed(relock, at - now)
    }

    private fun onRelockDue() {
        val decision = tracker?.onRelockDue(host.blockConfig.value, System.currentTimeMillis())
        if (decision is BlockDecision.Block) host.blockScreenLauncher.show(decision.packageName, relocked = true)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(relock)
        scope?.cancel()
        scope = null
        super.onDestroy()
    }
}
