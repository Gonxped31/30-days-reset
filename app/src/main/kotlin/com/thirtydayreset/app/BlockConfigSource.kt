package com.thirtydayreset.app

import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Builds the in-memory [BlockConfig] the blocking engine decides from, so a window change needs no
 * database read on the main thread. Blocking runs only while the reset is ACTIVE: paused, completed
 * and ended resets block nothing.
 */
fun blockConfigFlow(
    reset: ResetRepository,
    blockedApps: BlockedAppRepository,
    unlocks: UnlockRepository,
): Flow<BlockConfig> =
    combine(reset.observePlan(), blockedApps.observePackages(), unlocks.observeUnlockedUntil(), ::toBlockConfig)
        .distinctUntilChanged()

internal fun toBlockConfig(
    plan: ResetPlan?,
    packages: Set<String>,
    unlockedUntilEpochMs: Long?,
): BlockConfig =
    BlockConfig(
        resetActive = plan?.status == ResetStatus.ACTIVE,
        blockedPackages = packages,
        unlockedUntilEpochMs = unlockedUntilEpochMs,
    )
