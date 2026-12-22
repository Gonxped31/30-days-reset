package com.thirtydayreset.app.feature.block

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.thirtydayreset.app.feature.emergency.BootCountSource
import com.thirtydayreset.app.feature.emergency.ElapsedRealtimeSource
import com.thirtydayreset.app.feature.emergency.EmergencyRoute
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.data.ResetData
import com.thirtydayreset.unlock.NfcTagKeySource
import com.thirtydayreset.unlock.QrKeySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.time.Clock

/**
 * Hosts BL-01, BL-02, BL-03 and the emergency flow (EM-01..EM-03) inside [BlockActivity].
 *
 * [onFinish] closes the activity, which reveals the app that was blocked (or the caller).
 * [onGoHome] sends the person to the launcher and closes the activity: Back and "Back to home
 * screen" on BL-01 use it so Back never lands in the blocked app again.
 */
@Composable
fun BlockRoute(
    viewModel: BlockViewModel,
    onFinish: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val host by viewModel.host.collectAsStateWithLifecycle()
    // Access can end while this screen is up. Close rather than keep anyone in front of it.
    val paused by viewModel.closeForPause.collectAsStateWithLifecycle()
    LaunchedEffect(paused) { if (paused) onFinish() }
    val nfc = remember { NfcTagKeySource() }
    val qr = remember { QrKeySource() }
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }

    // Reader mode only works while this screen is in front. repeatOnLifecycle stops it on pause.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onNfcStateChanged(nfc.isAvailable(context)) }
    val locked = state as? BlockUiState.Locked
    val listenForNfc = locked != null && locked.keyKind == KeyKind.NFC_TAG && locked.nfcOn && !host.emergencyOpen && !paused
    LaunchedEffect(listenForNfc, activity) {
        if (!listenForNfc || activity == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val key = nfc.read(activity) ?: break
                viewModel.onKeyRead(key.sha256Hex)
                delay(NFC_RETRY_PAUSE_MS) // a tag held against the phone shouldn't be read in a tight loop
            }
        }
    }

    val scanRequest = (state as? BlockUiState.QrScan)?.scanRequest
    LaunchedEffect(scanRequest, activity) {
        if (scanRequest == null || activity == null) return@LaunchedEffect
        qr.read(activity)?.let { viewModel.onKeyRead(it.sha256Hex) }
    }

    val wrongKeyCount = locked?.wrongKeyCount ?: 0
    LaunchedEffect(wrongKeyCount) {
        if (wrongKeyCount > 0) haptics.performHapticFeedback(HapticFeedbackType.Reject)
    }

    val unlocked = state as? BlockUiState.Unlocked
    val windowOver = unlocked != null && unlocked.remainingMs <= 0L
    LaunchedEffect(windowOver) { if (windowOver) onFinish() }

    // Back leaves the block screen and never lands in the blocked app. On BL-03 and the emergency
    // pages it steps back one screen first. Home is never touched.
    BackHandler(enabled = host.emergencyOpen) {
        viewModel.onEmergencyClosed()
        if (host.emergencyOnly) onFinish()
    }
    BackHandler(enabled = !host.emergencyOpen && state is BlockUiState.QrScan) { viewModel.onEvent(BlockEvent.CloseScan) }
    BackHandler(enabled = !host.emergencyOpen && state is BlockUiState.Locked) { onGoHome() }

    val onEvent: (BlockEvent) -> Unit = { event ->
        when (event) {
            BlockEvent.BackToHome -> onGoHome()
            BlockEvent.Finish -> onFinish()
            BlockEvent.TurnOnNfc -> context.openNfcSettings()
            else -> viewModel.onEvent(event)
        }
    }

    val appIcon by rememberAppIcon(host.blockedPackage)
    Box(modifier = modifier.fillMaxSize()) {
        // Opened from Settings: the emergency pages stand alone, with nothing of BL-01 behind them.
        val standalone = host.emergencyOpen && host.emergencyOnly
        if (standalone || paused) {
            Blank()
        } else {
            when (val current = state) {
                BlockUiState.Loading -> Blank()
                is BlockUiState.Locked -> BlockScreen(current, appIcon, onEvent)
                is BlockUiState.QrScan -> QrScanScreen(current, onEvent)
                is BlockUiState.Unlocked -> UnlockSuccessScreen(current, onEvent)
            }
        }
        if (host.emergencyOpen && !paused) {
            EmergencyRoute(
                onDismiss = {
                    viewModel.onEmergencyClosed()
                    if (host.emergencyOnly) onFinish()
                },
                onUnlocked = viewModel::onEmergencyUnlocked,
            )
        }
    }
}

@Composable
private fun Blank() {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
}

/** The blocked app's launcher icon, loaded off the main thread. Null when it can't be read. */
@Composable
private fun rememberAppIcon(blockedPackage: String?): State<ImageBitmap?> {
    val packageManager = LocalContext.current.packageManager
    return produceState<ImageBitmap?>(initialValue = null, blockedPackage) {
        value =
            if (blockedPackage == null) {
                null
            } else {
                withContext(Dispatchers.Default) {
                    runCatching { packageManager.getApplicationIcon(blockedPackage).toBitmap(ICON_PX, ICON_PX).asImageBitmap() }.getOrNull()
                }
            }
    }
}

internal fun blockViewModelFactory(
    data: ResetData,
    contentResolver: ContentResolver,
    access: StateFlow<Boolean>,
) = vmFactory {
    BlockViewModel(
        reset = data.reset,
        keys = data.keys,
        letters = data.letters,
        checkIns = data.checkIns,
        blockedApps = data.blockedApps,
        unlocks = data.unlocks,
        clock = Clock.systemDefaultZone(),
        elapsed = ElapsedRealtimeSource.System,
        bootCount = BootCountSource.system(contentResolver),
        openTracker = RepeatedOpenTracker.Shared,
        access = access,
    )
}

private fun Context.openNfcSettings() {
    try {
        startActivity(Intent(Settings.ACTION_NFC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: android.content.ActivityNotFoundException) {
        // A device without an NFC settings page: the card keeps its "NFC is off" text.
    }
}

private tailrec fun Context.findActivity(): android.app.Activity? =
    when (this) {
        is android.app.Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

private const val NFC_RETRY_PAUSE_MS = 750L

/** Big enough for the icon on the block screen at any density; larger adaptive icons are scaled down. */
private const val ICON_PX = 256
