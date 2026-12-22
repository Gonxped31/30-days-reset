package com.thirtydayreset.app.feature.block

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.core.designsystem.ResetTheme

/**
 * Shown when a blocked app comes to the foreground. Shows a line from the user's day-1 letter,
 * offers "Tap your sticker" (NFC reader mode / QR fallback) and the emergency-unlock path.
 * Back/home must always work: never trap the user here. It never performs global actions: leaving
 * for the launcher is an ordinary start of the home screen.
 *
 * Also hosts the emergency unlock flow. Settings opens it directly with [EXTRA_OPEN_EMERGENCY].
 * The activity is singleTask, so a second block arrives in [onNewIntent].
 */
class BlockActivity : ComponentActivity() {
    private val viewModel: BlockViewModel by viewModels {
        val graph = (application as ResetApp).graph
        blockViewModelFactory(graph.data, contentResolver, graph.access)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A rotation or another configuration change keeps the view model: don't count it as a new block.
        if (savedInstanceState == null) announce(intent)
        val themeSettings = (application as ResetApp).graph.themeSettings
        setContent {
            val themeMode by themeSettings.mode.collectAsStateWithLifecycle()
            ResetTheme(themeMode) {
                BlockRoute(viewModel = viewModel, onFinish = ::finish, onGoHome = ::goHome)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        announce(intent)
    }

    private fun announce(intent: Intent) {
        viewModel.onLaunched(
            blockedPackage = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE),
            emergencyOnly = intent.getBooleanExtra(EXTRA_OPEN_EMERGENCY, false),
            relocked = intent.getBooleanExtra(EXTRA_RELOCKED, false),
        )
    }

    /** Starts the launcher the way any app would and closes this screen. Not a global action. */
    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "blocked_package"

        /** Boolean. True from Settings: show the emergency unlock flow (EM-01..EM-03) instead of BL-01. */
        const val EXTRA_OPEN_EMERGENCY = "open_emergency"

        /**
         * Boolean. True when the engine shows the block screen because an unlock window ended while
         * the app was in use: BL-01 then shows the "Time's up. Locked again." chip.
         */
        const val EXTRA_RELOCKED = "relocked"
    }
}
