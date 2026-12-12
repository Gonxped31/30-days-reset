package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

@Composable
internal fun UnlockDurationRoute(
    viewModel: UnlockDurationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeyGateEffect(state.gate, viewModel::onKeyRead)
    UnlockDurationScreen(
        state = state,
        onSelect = viewModel::onSelect,
        onGateCancel = viewModel::onGateCancel,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun UnlockDurationScreen(
    state: UnlockDurationUiState,
    onSelect: (Int) -> Unit,
    onGateCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.st01_unlock_title), onBack = onBack, modifier = modifier) {
        Text(
            text = stringResource(R.string.st02_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(Modifier.selectableGroup()) {
            state.options.forEach { minutes ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(
                                selected = minutes == state.selectedMinutes,
                                onClick = { onSelect(minutes) },
                                role = Role.RadioButton,
                            ).padding(vertical = ResetTheme.spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = minutes == state.selectedMinutes, onClick = null)
                    Text(
                        text = pluralStringResource(R.plurals.st_minutes, minutes, minutes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = ResetTheme.spacing.md),
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.st02_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InfoBanner(stringResource(R.string.st02_banner), Glyphs.Lock)
    }
    state.gate?.let { gate ->
        KeyGateSheet(
            title = stringResource(R.string.st_gate_title),
            body = null,
            wrong = gate.wrong,
            onCancel = onGateCancel,
            onEmergency = null,
        )
    }
}

@PreviewLightDark
@Composable
private fun UnlockDurationPreview() {
    ResetTheme { Surface { UnlockDurationScreen(UnlockDurationUiState(), {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun UnlockDurationGatePreview() {
    ResetTheme {
        Surface {
            KeyGateContent(stringResource(R.string.st_gate_title), null, wrong = false, onCancel = {}, onEmergency = null)
        }
    }
}

@PreviewLightDark
@Composable
private fun UnlockDurationWrongKeyPreview() {
    ResetTheme {
        Surface {
            KeyGateContent(stringResource(R.string.st_gate_title), null, wrong = true, onCancel = {}, onEmergency = null)
        }
    }
}
