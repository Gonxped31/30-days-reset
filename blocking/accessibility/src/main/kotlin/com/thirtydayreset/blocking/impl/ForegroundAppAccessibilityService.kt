package com.thirtydayreset.blocking.impl

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.thirtydayreset.blocking.api.BlockDecider
import com.thirtydayreset.blocking.api.BlockDecision
import com.thirtydayreset.blocking.api.BlockingHost

/**
 * PRIVACY INVARIANT (enforced by scripts/check-privacy.sh in CI):
 * read `event.packageName` and nothing else. Never touch event.source, event.text,
 * rootInActiveWindow, windows, or AccessibilityNodeInfo. Never log package names
 * outside debug builds. Never perform global actions (back/home) to fight the user.
 */
class ForegroundAppAccessibilityService : AccessibilityService() {
    private val host: BlockingHost get() = application as BlockingHost

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val foreground = event.packageName?.toString() ?: return
        val decision =
            BlockDecider.decide(
                foregroundPackage = foreground,
                ownPackage = packageName,
                config = host.blockConfig.value,
                nowEpochMs = System.currentTimeMillis(),
            )
        if (decision is BlockDecision.Block) host.blockScreenLauncher.show(decision.packageName)
        // TODO(M1): when an unlock window ends while a blocked app is still in front, re-show the
        //  block screen (schedule a check at unlockedUntilEpochMs using the last foreground package).
    }

    override fun onInterrupt() = Unit
}
