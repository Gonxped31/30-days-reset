package com.thirtydayreset.app

import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.ResetPlan
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.UnlockRepository
import com.thirtydayreset.core.data.blocks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/**
 * Builds the in-memory [BlockConfig] the blocking engine decides from, so a window change needs no
 * database read on the main thread. Blocking runs only while the reset is ACTIVE or KEPT_BLOCKING:
 * paused, completed and ended resets block nothing, and neither does letters-only mode ([access] false). The plan stays
 * as it is meanwhile, so blocking resumes by itself when access returns.
 */
fun blockConfigFlow(
    reset: ResetRepository,
    blockedApps: BlockedAppRepository,
    unlocks: UnlockRepository,
    access: Flow<Boolean> = flowOf(true),
): Flow<BlockConfig> =
    combine(reset.observePlan(), blockedApps.observePackages(), unlocks.observeUnlockedUntil(), access, ::toBlockConfig)
        .distinctUntilChanged()

/** False in letters-only mode, during a break and after an ended reset: nothing locks, so nothing needs unlocking. */
internal fun blockingRuns(
    plan: ResetPlan?,
    hasAccess: Boolean,
): Boolean = plan?.status?.blocks == true && hasAccess

internal fun toBlockConfig(
    plan: ResetPlan?,
    packages: Set<String>,
    unlockedUntilEpochMs: Long?,
    hasAccess: Boolean = true,
): BlockConfig =
    BlockConfig(
        resetActive = blockingRuns(plan, hasAccess),
        blockedPackages = packages,
        unlockedUntilEpochMs = unlockedUntilEpochMs,
    )
