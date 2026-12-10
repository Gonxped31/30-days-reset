package com.thirtydayreset.app

import android.content.Context
import android.content.Intent
import com.thirtydayreset.app.feature.block.BlockActivity
import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.blocking.api.BlockScreenLauncher
import com.thirtydayreset.blocking.api.BlockingEngine
import com.thirtydayreset.blocking.impl.BlockingEngineFactory
import com.thirtydayreset.core.data.ResetData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Manual dependency graph (ADR-0011). One instance, owned by ResetApp. ViewModels get their
 * dependencies from here through viewModelFactory { initializer { ... } }. Tests build fakes
 * directly instead of going through this class.
 */
class AppGraph(
    context: Context,
) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Encrypted on-device storage. One instance; the database opens lazily on first use. */
    val data: ResetData = ResetData.create(appContext)

    /** Resolves to whichever engine module Gradle bundled (-Preset.blocking=...). */
    val blockingEngine: BlockingEngine = BlockingEngineFactory.create(appContext)

    /** Derived from the database. Inactive until the first emission, so nothing is blocked by mistake. */
    val blockConfig: StateFlow<BlockConfig> =
        blockConfigFlow(data.reset, data.blockedApps, data.unlocks)
            .stateIn(appScope, SharingStarted.Eagerly, BlockConfig.Inactive)

    val blockScreenLauncher =
        BlockScreenLauncher { blockedPackage ->
            appContext.startActivity(
                Intent(appContext, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage),
            )
        }
}
