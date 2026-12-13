package com.thirtydayreset.app.feature.block

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.emergency.rememberClockTime
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.data.UnlockSource
import com.thirtydayreset.core.designsystem.ResetTheme

/** BL-02. Stateless: the countdown comes from [state], refreshed once a second by the view model. */
@Composable
fun UnlockSuccessScreen(
    state: BlockUiState.Unlocked,
    onEvent: (BlockEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val emergency = state.source == UnlockSource.EMERGENCY
    val duration = pluralStringResource(R.plurals.bl02_duration_minutes, state.durationMinutes, state.durationMinutes)
    val locksAt = rememberClockTime(state.endsAtMs)
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().lampGlow(ResetTheme.colors.lampGlow)) {
            Box(
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier
                            .widthIn(max = spacing.contentMaxWidth)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.ritualMargin, vertical = spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    CountdownRing(state.remainingMs, state.totalMs)
                    Text(
                        text =
                            if (emergency) {
                                stringResource(R.string.bl02_title_emergency, duration)
                            } else {
                                stringResource(R.string.bl02_title, duration)
                            },
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        // "9:58 p.m." already ends in a period, and the sentence adds its own.
                        text = stringResource(R.string.bl02_body, locksAt.removeSuffix(".")),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Chip(
                        text = stringResource(if (emergency) R.string.bl02_chip_emergency else R.string.bl02_chip_sticker),
                        icon = Glyphs.Check,
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Button(
                        onClick = { onEvent(BlockEvent.Finish) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
                    ) {
                        Text(
                            text =
                                state.openAppLabel?.let { stringResource(R.string.bl02_open_app, it) }
                                    ?: stringResource(R.string.bl02_done),
                        )
                    }
                }
            }
        }
    }
}

/** The ring drains with the time left. With reduced motion it stays full and only the number changes. */
@Composable
private fun CountdownRing(
    remainingMs: Long,
    totalMs: Long,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progressColor = MaterialTheme.colorScheme.tertiary
    val fraction = if (totalMs <= 0) 0f else (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
    val animated by animateFloatAsState(fraction, tween(durationMillis = 1_000, easing = LinearEasing), label = "ring")
    val shown = if (ResetTheme.reducedMotion) 1f else animated
    val seconds = ((remainingMs + 999L) / 1_000L).toInt()
    Box(
        modifier = Modifier.size(220.dp).semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(trackColor, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            drawArc(
                progressColor,
                startAngle = -90f,
                sweepAngle = 360f * shown,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Box(
            modifier = Modifier.size(172.dp).background(ResetTheme.colors.paperCard, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "%02d:%02d".format(seconds / 60, seconds % 60),
                    style = ResetTheme.text.countdown,
                )
                Text(
                    text = stringResource(R.string.bl02_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(name = "Day", showBackground = true, widthDp = 390, heightDp = 780)
@Preview(name = "Night", showBackground = true, widthDp = 390, heightDp = 780, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class UnlockDayAndNight

@UnlockDayAndNight
@Composable
private fun UnlockedStickerPreview() {
    ResetTheme {
        UnlockSuccessScreen(
            BlockUiState.Unlocked(UnlockSource.KEY, 15, 11 * 60_000L + 27_000L, 15 * 60_000L, 1_800_000_000_000L, "Scrollgram"),
            onEvent = {},
        )
    }
}

@UnlockDayAndNight
@Composable
private fun UnlockedNoAppPreview() {
    ResetTheme {
        UnlockSuccessScreen(
            BlockUiState.Unlocked(UnlockSource.KEY, 5, 5 * 60_000L, 5 * 60_000L, 1_800_000_000_000L, null),
            onEvent = {},
        )
    }
}

@UnlockDayAndNight
@Composable
private fun UnlockedEmergencyPreview() {
    ResetTheme {
        UnlockSuccessScreen(
            BlockUiState.Unlocked(UnlockSource.EMERGENCY, 30, 29 * 60_000L, 30 * 60_000L, 1_800_000_000_000L, null),
            onEvent = {},
        )
    }
}
