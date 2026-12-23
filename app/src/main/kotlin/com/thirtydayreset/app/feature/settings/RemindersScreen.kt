package com.thirtydayreset.app.feature.settings

import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalTime

@Composable
internal fun RemindersRoute(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onNotificationsChecked(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    RemindersScreen(
        state = state,
        onEnabledChange = viewModel::onEnabledChange,
        onTimeChange = viewModel::onTimeChange,
        onHeadsUpChange = viewModel::onHeadsUpChange,
        onEncouragementChange = viewModel::onEncouragementChange,
        onOpenSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun RemindersScreen(
    state: RemindersUiState,
    onEnabledChange: (Boolean) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
    onHeadsUpChange: (Boolean) -> Unit,
    onEncouragementChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    SettingsScaffold(title = stringResource(R.string.st05_title), onBack = onBack, modifier = modifier) {
        if (!state.notificationsAllowed) {
            SettingsCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
                ) {
                    Icon(Glyphs.Notifications, contentDescription = null)
                    Column(verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs)) {
                        Text(stringResource(R.string.st05_off_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.st05_off_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FilledTonalButton(onClick = onOpenSettings) { Text(stringResource(R.string.st05_off_action)) }
            }
        }
        val controlsEnabled = state.notificationsAllowed
        SwitchRow(R.string.st05_daily_switch, state.enabled, controlsEnabled, onEnabledChange)
        SettingsRow(
            title = stringResource(R.string.st05_daily_time, formatTimeOfDay(context, state.time)),
            supporting = null,
            onClick = if (controlsEnabled && state.enabled) ({ pickingTime = true }) else null,
            modifier = Modifier.padding(bottom = ResetTheme.spacing.xs),
        )
        SwitchRow(R.string.st05_heads_up_switch, state.headsUp, controlsEnabled, onHeadsUpChange)
        if (BuildConfig.FRIENDS_ENABLED) {
            SwitchRow(R.string.st05_encouragement_switch, state.encouragement, controlsEnabled, onEncouragementChange)
        }
        // TODO(M2): "Someone joins your group" (off by default) once that notification exists, and the
        // quiet hours row once the owner settles what it covers.
    }
    if (pickingTime) {
        TimeDialog(
            initial = state.time,
            onConfirm = {
                onTimeChange(it)
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
    }
}

@Composable
private fun SwitchRow(
    @StringRes label: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    initial: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val picker =
        rememberTimePickerState(
            initialHour = initial.hour,
            initialMinute = initial.minute,
            is24Hour =
                android.text.format.DateFormat
                    .is24HourFormat(context),
        )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ResetTheme.colors.dialogContainer,
        title = { Text(stringResource(R.string.st05_time_dialog_title)) },
        text = { TimePicker(state = picker) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(picker.hour, picker.minute)) }) { Text(stringResource(R.string.st_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.st_cancel)) } },
    )
}

@PreviewLightDark
@Composable
private fun RemindersOnPreview() {
    ResetTheme { Surface { RemindersScreen(RemindersUiState(time = LocalTime.of(21, 0)), {}, {}, {}, {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun RemindersOffPreview() {
    ResetTheme {
        Surface { RemindersScreen(RemindersUiState(enabled = false, headsUp = false, encouragement = false), {}, {}, {}, {}, {}, {}) }
    }
}

@PreviewLightDark
@Composable
private fun RemindersNotificationsOffPreview() {
    ResetTheme { Surface { RemindersScreen(RemindersUiState(notificationsAllowed = false), {}, {}, {}, {}, {}, {}) } }
}
