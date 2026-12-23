package com.thirtydayreset.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun EndResetRoute(
    viewModel: EndResetViewModel,
    onCancelled: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EndResetEffect.Cancelled -> onCancelled()
            }
        }
    }
    EndResetScreen(
        state = state,
        onStart = viewModel::onStart,
        onCancel = viewModel::onCancel,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
internal fun EndResetScreen(
    state: EndResetUiState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.st11_title), onBack = onBack, modifier = modifier) {
        when (state) {
            EndResetUiState.Loading -> Unit
            is EndResetUiState.Confirm -> ConfirmContent(state, onStart, onBack)
            is EndResetUiState.Waiting -> WaitingContent(state, onCancel, onBack)
        }
    }
}

@Composable
private fun ConfirmContent(
    state: EndResetUiState.Confirm,
    onStart: () -> Unit,
    onKeepGoing: () -> Unit,
) {
    PauseTile()
    Text(
        text = stringResource(R.string.st11_heading),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(state.body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Point(stringResource(if (state.blockingOff) R.string.st11_point_cancel else R.string.st11_point_blocking))
    state.letterDate?.let {
        Point(
            if (state.letterOpen) {
                stringResource(R.string.st11_point_letter_open)
            } else {
                stringResource(R.string.st11_point_letter, formatDate(it))
            },
        )
    }
    Point(stringResource(R.string.st11_point_calendar))
    Point(stringResource(R.string.st11_point_groups))
    Text(
        text = stringResource(R.string.st11_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight)) {
        Text(stringResource(R.string.st11_start))
    }
    TextButton(onClick = onKeepGoing, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.st11_keep_going)) }
}

@Composable
private fun WaitingContent(
    state: EndResetUiState.Waiting,
    onCancel: () -> Unit,
    onKeepWaiting: () -> Unit,
) {
    val context = LocalContext.current
    val endsAt = Instant.ofEpochMilli(state.endsAtMs).atZone(ZoneId.systemDefault()).toLocalTime()
    PauseTile()
    Text(
        text = stringResource(state.label),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.st11_waiting_value, state.remaining.hours, state.remaining.minutes),
        style = ResetTheme.text.countdown,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(state.body, formatTimeOfDay(context, endsAt)),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(R.string.st11_waiting_body2),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    InfoCard(stringResource(R.string.st11_changed_title), stringResource(state.changedBody, state.day))
    FilledTonalButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight)) {
        Text(stringResource(R.string.st11_cancel))
    }
    TextButton(onClick = onKeepWaiting, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.st11_keep_waiting)) }
}

@Composable
private fun Point(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
        Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The pause mark in a tertiary tile. Decorative. */
@Composable
private fun PauseTile() {
    val ink = MaterialTheme.colorScheme.onTertiaryContainer
    Box(
        modifier =
            Modifier
                .size(56.dp)
                .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.large)
                .clearAndSetSemantics { contentDescription = "" },
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { Box(Modifier.width(6.dp).height(22.dp).background(ink, MaterialTheme.shapes.extraSmall)) }
        }
    }
}

private fun formatDate(date: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)

@PreviewLightDark
@Composable
private fun EndResetConfirmPreview() {
    ResetTheme { Surface { EndResetScreen(EndResetUiState.Confirm(LocalDate.of(2027, 1, 8)), {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun EndResetConfirmNoLetterPreview() {
    ResetTheme { Surface { EndResetScreen(EndResetUiState.Confirm(null), {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun EndResetConfirmBlockingOffPreview() {
    ResetTheme { Surface { EndResetScreen(EndResetUiState.Confirm(LocalDate.of(2027, 1, 8), blockingOff = true), {}, {}, {}) } }
}

@PreviewLightDark
@Composable
private fun EndResetWaitingPreview() {
    ResetTheme {
        Surface {
            EndResetScreen(
                EndResetUiState.Waiting(WaitRemaining(18, 5), endsAtMs = 1_800_000_000_000L, day = 9),
                {},
                {},
                {},
            )
        }
    }
}

@Composable
private fun Preview(state: EndResetUiState) = ResetTheme { Surface { EndResetScreen(state, {}, {}, {}) } }

@PreviewLightDark
@Composable
private fun EndResetConfirmKeptPreview() =
    Preview(EndResetUiState.Confirm(LocalDate.of(2027, 1, 8), keptBlocking = true, letterOpen = true))

@PreviewLightDark
@Composable
private fun EndResetWaitingKeptPreview() = Preview(EndResetUiState.Waiting(WaitRemaining(18, 5), 0L, day = 30, keptBlocking = true))

@PreviewLightDark
@Composable
private fun EndResetWaitingOffPreview() = Preview(EndResetUiState.Waiting(WaitRemaining(18, 5), 0L, day = 9, blockingOff = true))
