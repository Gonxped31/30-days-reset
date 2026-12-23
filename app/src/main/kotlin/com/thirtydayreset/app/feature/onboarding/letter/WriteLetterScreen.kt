package com.thirtydayreset.app.feature.onboarding.letter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate

/** A prompt chip: its label, and the line it starts the letter with. */
private enum class Prompt(
    val labelRes: Int,
) {
    Why(R.string.on07_chip_why),
    Feel(R.string.on07_chip_feel),
    Evenings(R.string.on07_chip_evenings),
    Worried(R.string.on07_chip_worried),
}

/** ON-07 (Step 3 of 4). The letter is the person's own words: it is never logged or sent anywhere. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WriteLetterScreen(
    state: WriteLetterUiState,
    onBodyChange: (String) -> Unit,
    onStarter: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Null when the letter is written outside onboarding. */
    step: Int? = 3,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        step = step,
        onBack = onBack,
        bottomBar = {
            PrimaryAction(
                text = stringResource(R.string.on07_next),
                onClick = onNext,
                enabled = state.canContinue,
                disabledDescription = stringResource(R.string.on07_next_disabled_tb),
            )
        },
    ) {
        ScreenTitle(text = stringResource(R.string.on07_title), modifier = Modifier.padding(top = spacing.xs))
        Text(
            text = stringResource(R.string.on07_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.xs),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            for (prompt in Prompt.entries) {
                val label = stringResource(prompt.labelRes)
                val used = state.body.contains("$label:")
                FilterChip(
                    selected = used,
                    onClick = { if (!used) onStarter("$label: ") },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    leadingIcon =
                        if (used) {
                            { Icon(Glyphs.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                )
            }
        }
        Spacer(Modifier.height(spacing.md))
        LetterSheet(date = state.today, body = state.body, onBodyChange = onBodyChange)
        Spacer(Modifier.height(spacing.sm))
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                Glyphs.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(spacing.xs))
            Text(
                text = stringResource(R.string.on07_footer, rememberLongDate(state.unlockOn)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(spacing.xs))
            Text(
                text = stringResource(R.string.on07_counter, state.charCount, LetterText.MAX_LETTER_CHARS),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.overLimit) {
            Text(
                text = stringResource(R.string.on07_over_limit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = spacing.xxs).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(spacing.md))
    }
}

/** Letter paper: today's date, then the text on ruled lines, in the serif letter style. */
@Composable
private fun LetterSheet(
    date: LocalDate,
    body: String,
    onBodyChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ResetTheme.colors
    val spacing = ResetTheme.spacing
    val textStyle = ResetTheme.text.letterBody.copy(color = colors.onLetterPaper)
    val lineHeightPx = with(LocalDensity.current) { textStyle.lineHeight.toPx() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ResetShape.Letter,
        color = colors.letterPaper,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(spacing.md)) {
            Text(
                text = rememberLongDate(date),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onLetterPaper.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            )
            BasicTextField(
                value = body,
                onValueChange = onBodyChange,
                textStyle = textStyle,
                cursorBrush = SolidColor(colors.onLetterPaper),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp)
                        .padding(top = spacing.xs)
                        .drawBehind {
                            var y = lineHeightPx
                            while (y < size.height) {
                                drawLine(colors.letterRule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                                y += lineHeightPx
                            }
                        },
            )
        }
    }
}

// Previews --------------------------------------------------------------------------------------

private val previewToday = LocalDate.of(2026, 3, 14)
private val previewUnlock = previewToday.plusDays(29)

@Composable
private fun PreviewHost(body: String) {
    ResetTheme {
        WriteLetterScreen(
            state = WriteLetterUiState(body = body, today = previewToday, unlockOn = previewUnlock),
            onBodyChange = {},
            onStarter = {},
            onNext = {},
            onBack = {},
        )
    }
}

@DayNightPreviews
@Composable
private fun WriteLetterStartPreview() = PreviewHost("Dear me in April,\n\n")

@DayNightPreviews
@Composable
private fun WriteLetterWrittenPreview() =
    PreviewHost(
        "Dear me in April,\n\nWhy I'm doing this: I want my evenings back. I keep reaching for my phone without " +
            "deciding to. How I feel right now: tired, but hopeful.",
    )

@DayNightPreviews
@Composable
private fun WriteLetterOverLimitPreview() = PreviewHost("Dear me in April,\n\n" + "I want my evenings back. ".repeat(90))
