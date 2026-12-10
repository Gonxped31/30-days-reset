package com.thirtydayreset.blocking.api

/**
 * Remembers which app is in front so an engine can relock when an unlock window ends while the
 * blocked app is still open (docs/blocking.md). Pure, so it is unit-tested on the JVM. Holds only
 * the latest package name, in memory, never stored or logged.
 */
class ForegroundTracker(
    private val ownPackage: String,
) {
    /** The last package seen, ignoring overlays (status bar, notification shade) that sit on top of an app. */
    var lastPackage: String? = null
        private set

    fun onForeground(
        packageName: String,
        config: BlockConfig,
        nowEpochMs: Long,
    ): BlockDecision {
        if (packageName !in TRANSIENT) lastPackage = packageName
        return BlockDecider.decide(packageName, ownPackage, config, nowEpochMs)
    }

    /** Call when an unlock window has just ended. Blocks if the app in front is blocked. */
    fun onRelockDue(
        config: BlockConfig,
        nowEpochMs: Long,
    ): BlockDecision {
        val pkg = lastPackage ?: return BlockDecision.Allow
        return BlockDecider.decide(pkg, ownPackage, config, nowEpochMs)
    }

    /** Epoch ms at which [onRelockDue] should run, or null when no unlock window is open. */
    fun nextRelockAtMs(
        config: BlockConfig,
        nowEpochMs: Long,
    ): Long? = config.unlockedUntilEpochMs?.takeIf { config.resetActive && it > nowEpochMs }

    private companion object {
        val TRANSIENT = setOf("android", "com.android.systemui")
    }
}
