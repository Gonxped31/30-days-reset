package com.thirtydayreset.app.feature.onboarding.letter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.QuietAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.core.designsystem.DarkResetColorScheme
import com.thirtydayreset.core.designsystem.DarkResetExtendedColors
import com.thirtydayreset.core.designsystem.LocalResetColors
import com.thirtydayreset.core.designsystem.ResetShapes
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ResetTypography

/** ON-08. The letter as selectable strips (one pick), or a line of the person's own. */
@Composable
internal fun PickLineScreen(
    state: PickLineUiState,
    onSelect: (Int) -> Unit,
    onEditLong: (Int) -> Unit,
    onWriteOwn: () -> Unit,
    onCustomChange: (String) -> Unit,
    onUse: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        onBack = onBack,
        bottomBar = { PrimaryAction(text = stringResource(R.string.on08_use), onClick = onUse, enabled = state.canUse) },
    ) {
        ScreenTitle(text = stringResource(R.string.on08_title), modifier = Modifier.padding(top = spacing.xs))
        Text(
            text = stringResource(R.string.on08_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.xs),
        )
        Spacer(Modifier.height(spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs), modifier = Modifier.fillMaxWidth()) {
            state.options.forEachIndexed { index, option ->
                LineStrip(
                    option = option,
                    selected = state.selectedIndex == index,
                    onSelect = { onSelect(index) },
                    onEdit = { onEditLong(index) },
                )
            }
        }
        if (state.options.isNotEmpty() && !state.customOpen) {
            QuietAction(text = stringResource(R.string.on08_other), onClick = onWriteOwn)
        }
        if (state.customOpen) {
            Spacer(Modifier.height(spacing.xs))
            OutlinedTextField(
                value = state.customText,
                onValueChange = onCustomChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.on08_custom_label)) },
                supportingText = { Text(stringResource(R.string.on07_counter, state.customText.length, LetterText.MAX_CUSTOM_LINE_CHARS)) },
                shape = MaterialTheme.shapes.medium,
            )
        }
        state.chosenLine?.let { line ->
            Spacer(Modifier.height(spacing.md))
            BlockScreenPreview(line)
        }
        Spacer(Modifier.height(spacing.md))
    }
}

/** One sentence as a paper strip. Radio behavior: the whole strip is the target. */
@Composable
private fun LineStrip(
    option: LineOption,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val editLabel = stringResource(R.string.on08_edit_tb)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = ResetTheme.colors.paperCard,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .padding(horizontal = spacing.xs, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(spacing.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    text = option.shown,
                    style = ResetTheme.text.letterBody,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (option.isTrimmed) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.semantics { contentDescription = editLabel },
                    ) {
                        Text(stringResource(R.string.on08_edit), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** Preview of the block screen line. Always drawn with the night colors, like the block screen itself. */
@Composable
private fun BlockScreenPreview(
    line: String,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalResetColors provides DarkResetExtendedColors) {
        MaterialTheme(colorScheme = DarkResetColorScheme, typography = ResetTypography, shapes = ResetShapes) {
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(ResetTheme.spacing.xl)) {
                    Text(
                        text = stringResource(R.string.on08_preview_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(ResetTheme.spacing.sm))
                    Text(
                        text = stringResource(R.string.on08_preview_quote, line),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

// Previews --------------------------------------------------------------------------------------

private val previewOptions =
    listOf(
        LineOption("I want my evenings back.", "I want my evenings back."),
        LineOption("I keep reaching for my phone without deciding to.", "I keep reaching for my phone without deciding to."),
        LineOption("x".repeat(160), "x".repeat(130) + "…"),
    )

@Composable
private fun PreviewHost(state: PickLineUiState) {
    ResetTheme {
        PickLineScreen(
            state = state,
            onSelect = {},
            onEditLong = {},
            onWriteOwn = {},
            onCustomChange = {},
            onUse = {},
            onBack = {},
        )
    }
}

@DayNightPreviews
@Composable
private fun PickLineSelectedPreview() = PreviewHost(PickLineUiState(previewOptions, selectedIndex = 0, customOpen = false, customText = ""))

@DayNightPreviews
@Composable
private fun PickLineLongSentencePreview() =
    PreviewHost(PickLineUiState(previewOptions, selectedIndex = 2, customOpen = false, customText = ""))

@DayNightPreviews
@Composable
private fun PickLineCustomPreview() =
    PreviewHost(PickLineUiState(previewOptions, selectedIndex = null, customOpen = true, customText = "Tonight is mine."))

@DayNightPreviews
@Composable
private fun PickLineNoSentencesPreview() =
    PreviewHost(PickLineUiState(emptyList(), selectedIndex = null, customOpen = true, customText = ""))
