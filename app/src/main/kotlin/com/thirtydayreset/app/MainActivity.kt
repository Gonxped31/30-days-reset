package com.thirtydayreset.app

import android.content.Intent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.feature.friends.InviteLink
import com.thirtydayreset.app.feature.friends.parseInviteLink
import com.thirtydayreset.app.feature.settings.EXTRA_DATA_DELETED
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.ResetNavHost
import com.thirtydayreset.app.navigation.Routes
import com.thirtydayreset.app.reminders.KindWordNotifier
import com.thirtydayreset.app.reminders.NotificationTarget
import com.thirtydayreset.core.designsystem.ResetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** An invite link waiting to be opened; the nav host takes it once setup is done. */
    private var pendingInvite by mutableStateOf<InviteLink?>(null)

    /** The screen a tapped notification asks for; held like [pendingInvite]. */
    private var pendingTarget by mutableStateOf<NotificationTarget?>(null)

    private fun targetIn(intent: Intent) =
        NotificationTarget.parse(intent.getStringExtra(NotificationTarget.EXTRA), BuildConfig.FRIENDS_ENABLED)

    private fun inviteIn(intent: Intent?): InviteLink? {
        if (!BuildConfig.FRIENDS_ENABLED || intent?.action != Intent.ACTION_VIEW) return null
        return intent.dataString?.let { parseInviteLink(it, BuildConfig.INVITE_HOST) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        inviteIn(intent)?.let { pendingInvite = it }
        targetIn(intent)?.let { pendingTarget = it }
    }

    override fun onStart() {
        super.onStart()
        // Kind words are delivered when the app opens, and by a background check every few hours.
        if (BuildConfig.FRIENDS_ENABLED) {
            val graph = (application as ResetApp).graph
            graph.appScope.launch { runCatching { KindWordNotifier.checkAndNotify(applicationContext, graph) } }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as ResetApp).graph.onActivityResumed(this)
    }

    override fun onPause() {
        (application as ResetApp).graph.onActivityPaused(this)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        val graph = (application as ResetApp).graph
        if (savedInstanceState == null) {
            pendingInvite = inviteIn(intent)
            pendingTarget = targetIn(intent)
        }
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
                    start?.let {
                        ResetNavHost(
                            startDestination = it,
                            pendingInvite = pendingInvite,
                            onInviteOpened = { pendingInvite = null },
                            pendingTarget = pendingTarget,
                            onTargetOpened = { pendingTarget = null },
                        )
                    }
                    SnackbarHost(
                        snackbarHostState,
                        Modifier.align(Alignment.BottomCenter).safeDrawingPadding(),
                    )
                }
            }
        }
    }
}
