package com.thirtydayreset.app

import android.app.Application
import com.thirtydayreset.app.reminders.Notifications
import com.thirtydayreset.blocking.api.BlockConfig
import com.thirtydayreset.blocking.api.BlockScreenLauncher
import com.thirtydayreset.blocking.api.BlockingHost
import com.thirtydayreset.core.remote.RemoteSetup
import kotlinx.coroutines.flow.StateFlow

class ResetApp :
    Application(),
    BlockingHost {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        RemoteSetup.init(this, useEmulator = BuildConfig.DEBUG && BuildConfig.USE_FIREBASE_EMULATOR)
        graph = AppGraph(this)
        Notifications.ensureChannels(this)
        graph.startTimers()
    }

    override val blockConfig: StateFlow<BlockConfig> get() = graph.blockConfig
    override val blockScreenLauncher: BlockScreenLauncher get() = graph.blockScreenLauncher
}
