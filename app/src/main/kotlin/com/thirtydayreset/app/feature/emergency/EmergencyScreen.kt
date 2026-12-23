package com.thirtydayreset.app.feature.emergency

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/**
 * EM-01 (a bottom sheet over whatever is behind it), EM-02 and EM-03 (full screens).
 * Stateless: [EmergencyRoute] owns the state.
 */
@Composable
fun EmergencyScreen(
    state: EmergencyUiState,
    onEvent: (EmergencyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        EmergencyUiState.Loading -> Unit
        is EmergencyUiState.Intro -> EmergencyIntroSheet(state, onEvent)
        is EmergencyUiState.Waiting -> EmergencyWaiting(state, onEvent, modifier)
        is EmergencyUiState.Ready -> EmergencyReady(state, onEvent, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmergencyIntroSheet(
    state: EmergencyUiState.Intro,
    onEvent: (EmergencyEvent) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(EmergencyEvent.Dismiss) },
        containerColor = ResetTheme.colors.sheetContainer,
        scrimColor = ResetTheme.colors.scrim,
        shape = ResetShape.BottomSheet,
    ) {
        EmergencyIntroContent(state, onEvent)
    }
}

@Composable
private fun EmergencyIntroContent(
    state: EmergencyUiState.Intro,
    onEvent: (EmergencyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val duration = pluralStringResource(R.plurals.em_duration_minutes, state.unlockMinutes, state.unlockMinutes)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xl)
                .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.em01_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.em01_body),
            style = MaterialTheme.typography.bodyLarge,
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Bullet(stringResource(R.string.em01_bullet_one_unlock, duration))
            Bullet(stringResource(R.string.em01_bullet_cancel))
            Bullet(stringResource(R.string.em01_bullet_lost_sticker))
        }
        Button(
            onClick = { onEvent(EmergencyEvent.StartWait) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.em01_start))
        }
        TextButton(
            onClick = { onEvent(EmergencyEvent.Dismiss) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.em01_not_now))
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs)) {
        Text(text = "•", style = MaterialTheme.typography.bodyMedium)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmergencyWaiting(
    state: EmergencyUiState.Waiting,
    onEvent: (EmergencyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val duration = pluralStringResource(R.plurals.em_duration_minutes, state.unlockMinutes, state.unlockMinutes)
    val readyAt = rememberClockTime(state.readyAtMs)
    EmergencyPage(title = stringResource(R.string.em02_title), modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Icon(
                imageVector = KeyIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(spacing.xxl),
            )
            Text(
                text = stringResource(R.string.em02_ready_in),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.em02_remaining, state.remainingHours, state.remainingMinutes),
                style = ResetTheme.text.countdown,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = stringResource(R.string.em02_body, readyAt, duration),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.em02_body_muted),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InfoCard(
            title = stringResource(R.string.em02_card_title),
            body =
                when {
                    state.keptBlocking && state.location != null -> stringResource(R.string.em02_card_body_kept, state.location)
                    state.keptBlocking -> stringResource(R.string.em02_card_body_kept_no_location)
                    state.location != null -> stringResource(R.string.em02_card_body, state.day, state.location)
                    else -> stringResource(R.string.em02_card_body_no_location, state.day)
                },
        )
        FilledTonalButton(
            onClick = { onEvent(EmergencyEvent.CancelRequest) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.em02_cancel))
        }
        TextButton(
            onClick = { onEvent(EmergencyEvent.Dismiss) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.em02_keep_waiting))
        }
    }
}

@Composable
private fun EmergencyReady(
    state: EmergencyUiState.Ready,
    onEvent: (EmergencyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val duration = pluralStringResource(R.plurals.em_duration_minutes, state.unlockMinutes, state.unlockMinutes)
    EmergencyPage(title = null, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Icon(
                imageVector = KeyIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(spacing.xxxl),
            )
            Text(
                text = stringResource(R.string.em03_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            text = stringResource(R.string.em03_body, duration),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.em03_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onEvent(EmergencyEvent.UnlockNow) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.em03_unlock, duration))
        }
        TextButton(
            onClick = { onEvent(EmergencyEvent.Dismiss) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.em03_save_for_later))
        }
    }
}

/** The shared frame of EM-02 and EM-03: full screen, safe areas, a readable column. */
@Composable
private fun EmergencyPage(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = ResetTheme.spacing
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.ritualMargin, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    body: String,
) {
    val spacing = ResetTheme.spacing
    Surface(
        color = ResetTheme.colors.paperCard,
        shape = ResetShape.Card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(name = "Day", showBackground = true, widthDp = 390, heightDp = 780)
@Preview(name = "Night", showBackground = true, widthDp = 390, heightDp = 780, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class EmergencyDayAndNight

@EmergencyDayAndNight
@Composable
private fun IntroPreview() {
    ResetTheme {
        Surface(color = ResetTheme.colors.sheetContainer) {
            EmergencyIntroContent(EmergencyUiState.Intro(unlockMinutes = 15), onEvent = {}, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

@EmergencyDayAndNight
@Composable
private fun WaitingPreview() {
    ResetTheme {
        EmergencyWaiting(
            EmergencyUiState.Waiting(
                remainingHours = 23,
                remainingMinutes = 41,
                readyAtMs = 1_800_000_000_000L,
                unlockMinutes = 15,
                day = 18,
                location = "kitchen drawer",
            ),
            onEvent = {},
        )
    }
}

@EmergencyDayAndNight
@Composable
private fun WaitingKeptBlockingPreview() =
    ResetTheme { EmergencyWaiting(EmergencyUiState.Waiting(23, 41, 1_800_000_000_000L, 15, 30, "kitchen drawer", true), onEvent = {}) }

@EmergencyDayAndNight
@Composable
private fun WaitingNoLocationPreview() {
    ResetTheme {
        EmergencyWaiting(
            EmergencyUiState.Waiting(
                remainingHours = 0,
                remainingMinutes = 5,
                readyAtMs = 1_800_000_000_000L,
                unlockMinutes = 5,
                day = 3,
                location = null,
            ),
            onEvent = {},
        )
    }
}

@EmergencyDayAndNight
@Composable
private fun ReadyPreview() {
    ResetTheme { EmergencyReady(EmergencyUiState.Ready(unlockMinutes = 30), onEvent = {}) }
}
