package com.thirtydayreset.app.feature.pairing

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/** Everything the ON-05 screen can ask for. The Route turns these into view model calls and navigation. */
internal sealed interface PairAction {
    data object Back : PairAction

    data object TurnOnNfc : PairAction

    data object Continue : PairAction

    data object UseQr : PairAction

    data object NoSticker : PairAction

    data object DismissSheet : PairAction
}

@Composable
internal fun PairRoute(
    onOpenQr: () -> Unit,
    onReplaceWithQr: () -> Unit,
    onOpenWhere: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as ResetApp
    val viewModel: PairViewModel =
        viewModel(factory = viewModelFactory { initializer { PairViewModel(app.graph.data.keys) } })
    val state by viewModel.state.collectAsState()
    val activity = remember(context) { context.findActivity() }
    val nfc = remember(activity) { ActivityNfcPairing(activity) }

    // Reader mode only works in the foreground. Cancelling on pause stops it; resuming (for
    // example after the NFC settings page) starts listening again.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(nfc, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.listen(nfc) }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PairEvent.OpenQr -> onOpenQr()
                PairEvent.ReplaceWithQr -> onReplaceWithQr()
                PairEvent.OpenWhere -> onOpenWhere()
            }
        }
    }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.status == PairStatus.Paired) {
        if (state.status == PairStatus.Paired) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    PairScreen(
        state = state,
        onAction = { action ->
            when (action) {
                PairAction.Back -> onBack()
                PairAction.TurnOnNfc -> context.openNfcSettings()
                PairAction.Continue -> viewModel.onContinue()
                PairAction.UseQr -> viewModel.onUseQr()
                PairAction.NoSticker -> viewModel.onNoStickerClicked()
                PairAction.DismissSheet -> viewModel.onNoStickerDismissed()
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun PairScreen(
    state: PairUiState,
    onAction: (PairAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paired = state.status == PairStatus.Paired
    PairingScaffold(
        onBack = { onAction(PairAction.Back) },
        modifier = modifier,
        actions = {
            when (state.status) {
                PairStatus.NfcOff ->
                    PrimaryAction(stringResource(R.string.on05_turn_on_nfc)) { onAction(PairAction.TurnOnNfc) }
                PairStatus.Paired ->
                    PrimaryAction(stringResource(R.string.on05_continue)) { onAction(PairAction.Continue) }
                else -> Unit
            }
            if (!paired) {
                TextButton(
                    onClick = { onAction(PairAction.UseQr) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                ) {
                    Icon(PairingIcons.QrCode, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(ResetTheme.spacing.xxs))
                    Text(stringResource(R.string.on05_use_qr), style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = { onAction(PairAction.NoSticker) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                ) {
                    Text(stringResource(R.string.on05_no_sticker), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
    ) {
        Spacer(Modifier.size(ResetTheme.spacing.md))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            StickerGraphic(
                mode =
                    when (state.status) {
                        PairStatus.Listening, PairStatus.Reading, PairStatus.ReadFailed -> StickerMode.Listening
                        PairStatus.Paired -> StickerMode.Paired
                        PairStatus.Checking, PairStatus.NfcOff -> StickerMode.Idle
                    },
            )
        }
        Text(
            text = stringResource(if (paired) R.string.on05_title_paired else R.string.on05_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ResetTheme.spacing.xs),
        )
        Text(
            text = stringResource(if (paired) R.string.on05_body_paired else R.string.on05_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = ResetTheme.spacing.sm),
        )
        StatusLine(
            status = state.status,
            modifier = Modifier.padding(top = ResetTheme.spacing.md),
        )
        if (!paired) TipCard(Modifier.padding(top = ResetTheme.spacing.lg))
        Spacer(Modifier.size(ResetTheme.spacing.md))
    }
    if (state.noStickerSheetVisible) {
        NoStickerSheet(
            onUseQr = { onAction(PairAction.UseQr) },
            onDismiss = { onAction(PairAction.DismissSheet) },
        )
    }
}

@Composable
private fun StatusLine(
    status: PairStatus,
    modifier: Modifier = Modifier,
) {
    if (status == PairStatus.Checking) return
    val text =
        when (status) {
            PairStatus.Listening -> R.string.on05_status_listening
            PairStatus.Reading -> R.string.on05_status_reading
            PairStatus.Paired -> R.string.on05_status_paired
            PairStatus.ReadFailed -> R.string.on05_error_read
            PairStatus.NfcOff -> R.string.on05_nfc_off
            PairStatus.Checking -> return
        }
    Row(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        when (status) {
            PairStatus.Listening -> PulsingDot(pulsing = true)
            PairStatus.Reading -> PulsingDot(pulsing = false)
            PairStatus.ReadFailed ->
                Icon(
                    PairingIcons.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            else -> Unit
        }
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.titleSmall,
            color =
                if (status == PairStatus.ReadFailed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
    }
}

/** The mustard dot of the listening status. Static when reduced motion is on. */
@Composable
private fun PulsingDot(
    pulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    val animate = pulsing && !ResetTheme.reducedMotion
    val haloScale =
        if (animate) {
            rememberInfiniteTransition(label = "listening dot")
                .animateFloat(
                    initialValue = 1f,
                    targetValue = 1.6f,
                    animationSpec = infiniteRepeatable(tween(ResetTheme.motion.ripplePeriodMillis), RepeatMode.Reverse),
                    label = "halo",
                ).value
        } else {
            1f
        }
    val color = ResetTheme.colors.dayTodayRing
    Box(modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(DOT_SIZE_DP)
                .scale(haloScale * HALO_RATIO)
                .background(color.copy(alpha = 0.18f), CircleShape),
        )
        Box(Modifier.size(DOT_SIZE_DP).background(color, CircleShape))
    }
}

@Composable
private fun TipCard(modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(ResetTheme.colors.paperCard, ResetShape.Card)
                .padding(ResetTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            PairingIcons.Place,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Column {
            Text(
                text = stringResource(R.string.on05_tip_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.on05_tip_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = ResetTheme.spacing.xxs),
            )
        }
    }
}

@Composable
internal fun PrimaryAction(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoStickerSheet(
    onUseQr: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ResetTheme.colors.sheetContainer,
        scrimColor = ResetTheme.colors.scrim,
        shape = ResetShape.BottomSheet,
    ) {
        NoStickerSheetContent(onUseQr = onUseQr, onClose = onDismiss)
    }
}

@Composable
private fun NoStickerSheetContent(
    onUseQr: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = ResetTheme.spacing.ritualMargin)
                .padding(bottom = ResetTheme.spacing.xl),
    ) {
        Text(
            text = stringResource(R.string.on05_sheet_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        PrimaryAction(
            text = stringResource(R.string.on05_sheet_use_qr),
            modifier = Modifier.padding(top = ResetTheme.spacing.xl),
            onClick = onUseQr,
        )
        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.on05_sheet_close), style = MaterialTheme.typography.labelLarge)
        }
    }
}

internal fun Context.findActivity(): Activity {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    error("No activity in this context")
}

private fun Context.openNfcSettings() {
    try {
        startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
}

private val DOT_SIZE_DP = 12.dp
private const val HALO_RATIO = 1.5f

@DayNightPreviews
@Composable
private fun PairListeningPreview() = PairPreview(PairUiState(PairStatus.Listening))

@DayNightPreviews
@Composable
private fun PairReadingPreview() = PairPreview(PairUiState(PairStatus.Reading))

@DayNightPreviews
@Composable
private fun PairPairedPreview() = PairPreview(PairUiState(PairStatus.Paired))

@DayNightPreviews
@Composable
private fun PairReadFailedPreview() = PairPreview(PairUiState(PairStatus.ReadFailed))

@DayNightPreviews
@Composable
private fun PairNfcOffPreview() = PairPreview(PairUiState(PairStatus.NfcOff))

@DayNightPreviews
@Composable
private fun NoStickerSheetPreview() {
    ResetTheme {
        Box(Modifier.background(ResetTheme.colors.sheetContainer)) {
            NoStickerSheetContent(onUseQr = {}, onClose = {})
        }
    }
}

@Composable
private fun PairPreview(state: PairUiState) {
    ResetTheme { PairScreen(state = state, onAction = {}) }
}
