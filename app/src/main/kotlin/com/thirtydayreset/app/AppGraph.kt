package com.thirtydayreset.app

import android.content.Context
import android.content.Intent
import com.thirtydayreset.app.feature.block.BlockActivity
import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.blocking.api.BlockScreenLauncher
import com.thirtydayreset.blocking.api.BlockingEngine
import com.thirtydayreset.blocking.impl.BlockingEngineFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Manual dependency graph (ADR-0011). One instance, owned by ResetApp. ViewModels get their
 * dependencies from here through viewModelFactory { initializer { ... } }. Tests build fakes
 * directly instead of going through this class.
 */
class AppGraph(
    context: Context,
) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob())

    /** Resolves to whichever engine module Gradle bundled (-Preset.blocking=...). */
    val blockingEngine: BlockingEngine = BlockingEngineFactory.create(appContext)

    // TODO(M1): derive from :core:data (blocked apps, active reset, current unlock window).
    private val _blockConfig = MutableStateFlow(BlockConfig.Inactive)
    val blockConfig: StateFlow<BlockConfig> = _blockConfig

    val blockScreenLauncher =
        BlockScreenLauncher { blockedPackage ->
            appContext.startActivity(
                Intent(appContext, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, blockedPackage),
            )
        }
}
