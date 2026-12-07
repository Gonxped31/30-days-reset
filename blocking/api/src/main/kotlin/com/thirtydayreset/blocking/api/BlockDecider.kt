package com.thirtydayreset.blocking.api

sealed interface BlockDecision {
    data object Allow : BlockDecision

    data class Block(
        val packageName: String,
    ) : BlockDecision
}

/**
 * Pure decision logic shared by both engines. Keep it free of Android calls so it stays
 * unit-testable on the JVM.
 */
object BlockDecider {
    /**
     * Never blocked, whatever the config says: the user must always be able to reach
     * settings, the store, the phone, and this app (to uninstall or stop the reset).
     * The app picker should already hide these; this is defence in depth.
     */
    val alwaysAllowed: Set<String> =
        setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.vending",
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
        )

    fun decide(
        foregroundPackage: String,
        ownPackage: String,
        config: BlockConfig,
        nowEpochMs: Long,
    ): BlockDecision {
        if (!config.resetActive) return BlockDecision.Allow
        if (foregroundPackage == ownPackage || foregroundPackage.startsWith("$ownPackage.")) return BlockDecision.Allow
        if (foregroundPackage in alwaysAllowed) return BlockDecision.Allow
        if (foregroundPackage !in config.blockedPackages) return BlockDecision.Allow
        val unlockedUntil = config.unlockedUntilEpochMs
        if (unlockedUntil != null && nowEpochMs < unlockedUntil) return BlockDecision.Allow
        return BlockDecision.Block(foregroundPackage)
    }
}
