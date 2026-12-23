package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Longest location label the data layer keeps. */
private const val LOCATION_MAX = 30

@Composable
internal fun StickerRoute(
    viewModel: StickerViewModel,
    onStartPairing: (RePair) -> Unit,
    onEmergency: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeyGateEffect(state.gate, viewModel::onKeyRead)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is StickerEffect.StartPairing -> onStartPairing(effect.how)
            }
        }
    }
    StickerScreen(
        state = state,
        onSaveLocation = viewModel::onSaveLocation,
        onPairNew = { viewModel.onRePair(RePair.STICKER) },
        onUseQr = { viewModel.onRePair(RePair.QR) },
        onEmergency = onEmergency,
        onGateCancel = viewModel::onGateCancel,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun StickerScreen(
    state: StickerUiState,
    onSaveLocation: (String) -> Unit,
    onPairNew: () -> Unit,
    onUseQr: () -> Unit,
    onEmergency: () -> Unit,
    onGateCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    SettingsScaffold(title = stringResource(R.string.st04_title), onBack = onBack, modifier = modifier) {
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
            ) {
                StickerBadge()
                Column(Modifier.weight(1f)) {
                    Text(
                        text =
                            state.pairedOn?.let { stringResource(R.string.st04_paired_on, formatDate(it)) }
                                ?: stringResource(R.string.st04_none),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (state.location != null) {
                        Text(
                            text = state.location,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.pairedOn != null) {
                    IconButton(onClick = { editing = true }) {
                        Icon(SettingsIcons.Edit, contentDescription = stringResource(R.string.st04_location_edit))
                    }
                }
            }
        }
        SettingsRow(stringResource(R.string.st04_pair_new), null, onClick = onPairNew)
        SettingsRow(stringResource(R.string.st04_use_qr), null, onClick = onUseQr)
        if (state.showEmergency) {
            SettingsRow(stringResource(R.string.st04_emergency), null, onClick = onEmergency)
        }
    }
    if (editing) {
        LocationDialog(
            initial = state.location.orEmpty(),
            onSave = {
                onSaveLocation(it)
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
    state.gate?.let { gate ->
        KeyGateSheet(
            title = stringResource(R.string.st_gate_title),
            body = null,
            wrong = gate.wrong,
            onCancel = onGateCancel,
            onEmergency = onEmergency.takeIf { state.showEmergency },
        )
    }
}

@Composable
private fun LocationDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ResetTheme.colors.dialogContainer,
        title = { Text(stringResource(R.string.st04_location_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(LOCATION_MAX) },
                label = { Text(stringResource(R.string.st04_location_field)) },
                supportingText = { Text(stringResource(R.string.st04_location_counter, text.length, LOCATION_MAX)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.st_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.st_cancel)) } },
    )
}

private fun formatDate(date: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)

@PreviewLightDark
@Composable
private fun StickerPairedPreview() {
    ResetTheme {
        Surface {
            StickerScreen(StickerUiState(LocalDate.of(2026, 12, 7), "Kitchen drawer"), {}, {}, {}, {}, {}, {})
        }
    }
}

@PreviewLightDark
@Composable
private fun StickerNotPairedPreview() {
    ResetTheme { Surface { StickerScreen(StickerUiState(), {}, {}, {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun StickerNoAccessPreview() {
    ResetTheme {
        Surface {
            StickerScreen(StickerUiState(LocalDate.of(2026, 12, 7), showEmergency = false), {}, {}, {}, {}, {}, {})
        }
    }
}

@PreviewLightDark
@Composable
private fun StickerGatePreview() {
    ResetTheme {
        Surface {
            KeyGateContent(
                title = stringResource(R.string.st_gate_title),
                body = null,
                wrong = false,
                onCancel = {},
                onEmergency = {},
            )
        }
    }
}
