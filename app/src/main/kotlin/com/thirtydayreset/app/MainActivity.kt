package com.thirtydayreset.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.feature.settings.EXTRA_DATA_DELETED
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.ResetNavHost
import com.thirtydayreset.app.navigation.Routes
import com.thirtydayreset.app.reminders.KindWordNotifier
import com.thirtydayreset.core.designsystem.ResetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        // Kind words are delivered when the app opens, and by a background check every few hours.
        if (BuildConfig.FRIENDS_ENABLED) {
            val graph = (application as ResetApp).graph
            graph.appScope.launch { runCatching { KindWordNotifier.checkAndNotify(applicationContext, graph) } }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        val graph = (application as ResetApp).graph
        // Only the launch right after a wipe says so; a rotation or a later launch does not.
        val showDeleted = savedInstanceState == null && intent.getBooleanExtra(EXTRA_DATA_DELETED, false)
        setContent {
            val themeMode by graph.themeSettings.mode.collectAsStateWithLifecycle()
            ResetTheme(themeMode) {
                // A plan exists from the moment the letter is sealed; before that, onboarding starts over.
                val start by produceState<String?>(null) {
                    value =
                        withContext(Dispatchers.IO) {
                            if (graph.data.reset.getPlan() != null) Routes.HOME else OnboardingFlow.start
                        }
                }
                val snackbarHostState = remember { SnackbarHostState() }
                val deleted = stringResource(R.string.st08_snackbar_deleted)
                LaunchedEffect(Unit) { if (showDeleted) snackbarHostState.showSnackbar(deleted) }
                Box {
                    start?.let { ResetNavHost(startDestination = it) }
                    SnackbarHost(
                        snackbarHostState,
                        Modifier.align(Alignment.BottomCenter).safeDrawingPadding(),
                    )
                }
            }
        }
    }
}
