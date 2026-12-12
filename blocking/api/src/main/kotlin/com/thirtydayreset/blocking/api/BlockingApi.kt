package com.thirtydayreset.blocking.api

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/**
 * Contract between :app and the bundled blocking engine (:blocking:accessibility or
 * :blocking:usagestats). Engines only learn WHICH package is in the foreground; they
 * never read screen content. Rules: docs/blocking.md
 *
 * Every engine module exposes the same entry point,
 * `com.thirtydayreset.blocking.impl.BlockingEngineFactory.create(context): BlockingEngine`,
 * so :app compiles against whichever module Gradle bundles (-Preset.blocking=...).
 */
interface BlockingEngine {
    val kind: EngineKind

    /** Grants the user must give, in order. Each needs its own disclosure screen first. */
    val requirements: List<Requirement>

    fun isMet(requirement: Requirement): Boolean

    /** Intent that opens the system settings page for [requirement]. */
    fun settingsIntent(requirement: Requirement): Intent

    /** Start observing if the engine owns its lifecycle (usagestats). No-op for accessibility. */
    fun start()

    fun stop()
}

enum class EngineKind { ACCESSIBILITY, USAGE_STATS }

enum class Requirement { ACCESSIBILITY_SERVICE, USAGE_ACCESS, DISPLAY_OVER_APPS }

/** On-device state the engine decides from. Built by :app from :core:data. */
data class BlockConfig(
    val resetActive: Boolean,
    val blockedPackages: Set<String>,
    /** End of the current unlock window (sticker/QR tap or emergency unlock), or null. */
    val unlockedUntilEpochMs: Long?,
) {
    companion object {
        val Inactive = BlockConfig(resetActive = false, blockedPackages = emptySet(), unlockedUntilEpochMs = null)
    }
}

/**
 * Implemented by the Application class. System-instantiated services (AccessibilityService,
 * foreground service) reach app state through this, because they cannot take constructor args.
 */
interface BlockingHost {
    val blockConfig: StateFlow<BlockConfig>
    val blockScreenLauncher: BlockScreenLauncher
}

fun interface BlockScreenLauncher {
    /**
     * Shows the block screen over [blockedPackage]. [relocked] is true when an unlock window ran
     * out while that app was in use, so the screen can say time is up instead of greeting a fresh open.
     */
    fun show(
        blockedPackage: String,
        relocked: Boolean,
    )
}
