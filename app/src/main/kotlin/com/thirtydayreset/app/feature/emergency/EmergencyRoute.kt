package com.thirtydayreset.app.feature.emergency

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.ResetData
import kotlinx.coroutines.flow.StateFlow
import java.time.Clock

/**
 * Hosts EM-01..EM-03 inside the block activity. The state follows the stored request, so it picks
 * up where the person left off: no request is EM-01, a running wait is EM-02, a finished one EM-03.
 *
 * [onDismiss] means "close this and go back where you were" (BL-01, or the caller when it was
 * opened from Settings). [onUnlocked] gets the window that just started, for BL-02.
 */
@Composable
fun EmergencyRoute(
    onDismiss: () -> Unit,
    onUnlocked: (startedAtMs: Long, endsAtMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as ResetApp).graph
    val data = graph.data
    val viewModel: EmergencyViewModel =
        viewModel(factory = remember(data) { emergencyViewModelFactory(data, context.contentResolver, graph.access) })
    val state by viewModel.state.collectAsStateWithLifecycle()

    // After cancel or unlock the stored request changes before the screen closes. Stop drawing so
    // EM-01 doesn't flash in between.
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                EmergencyEffect.Dismissed -> onDismiss()
                EmergencyEffect.Cancelled -> {
                    Toast.makeText(context, R.string.em02_cancelled_toast, Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
                is EmergencyEffect.Unlocked -> onUnlocked(effect.startedAtMs, effect.endsAtMs)
            }
        }
    }

    if (!closing) {
        EmergencyScreen(
            state = state,
            onEvent = { event ->
                if (event == EmergencyEvent.CancelRequest || event == EmergencyEvent.UnlockNow) closing = true
                viewModel.onEvent(event)
            },
            modifier = modifier,
        )
    }
}

private fun emergencyViewModelFactory(
    data: ResetData,
    contentResolver: android.content.ContentResolver,
    access: StateFlow<Boolean>,
) = vmFactory {
    EmergencyViewModel(
        unlocks = data.unlocks,
        reset = data.reset,
        keys = data.keys,
        checkIns = data.checkIns,
        clock = Clock.systemDefaultZone(),
        elapsed = ElapsedRealtimeSource.System,
        bootCount = BootCountSource.system(contentResolver),
        access = access,
    )
}
