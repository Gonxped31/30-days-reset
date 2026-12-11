package com.thirtydayreset.app.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetTheme

@Composable
internal fun DeleteDataRoute(
    viewModel: DeleteDataViewModel,
    onManageSubscription: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DeleteDataScreen(
        state = state,
        onExportedChange = viewModel::onExportedChange,
        onDelete = viewModel::onDelete,
        onManageSubscription = onManageSubscription,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun DeleteDataScreen(
    state: DeleteDataUiState,
    onExportedChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onManageSubscription: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.phase == DeletePhase.Deleting) {
        // The wipe can't be interrupted: swallow back until the app restarts.
        BackHandler {}
        DeletingScreen(modifier)
        return
    }
    SettingsScaffold(title = stringResource(R.string.st08_title), onBack = onBack, modifier = modifier) {
        Text(
            text = stringResource(R.string.st08_heading),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.st08_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.phase == DeletePhase.Failed) {
            Text(
                text = stringResource(R.string.st08_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ResetTheme.spacing.minTouchTarget)
                    .toggleable(value = state.exported, role = Role.Checkbox, onValueChange = onExportedChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = state.exported, onCheckedChange = null)
            Text(
                text = stringResource(R.string.st08_checkbox),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = ResetTheme.spacing.sm),
            )
        }
        Button(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
        ) {
            Icon(SettingsIcons.Delete, contentDescription = null)
            Text(stringResource(R.string.st08_delete), modifier = Modifier.padding(start = ResetTheme.spacing.xs))
        }
        OutlinedButton(
            onClick = onManageSubscription,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.st08_manage))
        }
    }
}

@Composable
private fun DeletingScreen(modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(ResetTheme.spacing.ritualMargin)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    text = stringResource(R.string.st08_deleting_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.st08_deleting_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                LinearProgressIndicator(color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun DeleteConfirmPreview() {
    ResetTheme { Surface { DeleteDataScreen(DeleteDataUiState(), {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun DeleteExportedPreview() {
    ResetTheme { Surface { DeleteDataScreen(DeleteDataUiState(exported = true), {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun DeleteFailedPreview() {
    ResetTheme { Surface { DeleteDataScreen(DeleteDataUiState(phase = DeletePhase.Failed), {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun DeletingPreview() {
    ResetTheme { Surface { DeleteDataScreen(DeleteDataUiState(phase = DeletePhase.Deleting), {}, {}, {}, {}) } }
}
