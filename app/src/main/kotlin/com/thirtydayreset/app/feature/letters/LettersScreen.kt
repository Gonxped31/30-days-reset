package com.thirtydayreset.app.feature.letters

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.home.HomeFormat
import com.thirtydayreset.app.feature.home.HomeIcons
import com.thirtydayreset.app.feature.home.MainTab
import com.thirtydayreset.app.feature.home.MainTabBar
import com.thirtydayreset.app.feature.home.PaperCard
import com.thirtydayreset.app.feature.home.WarnBanner
import com.thirtydayreset.app.feature.home.rememberLocale
import com.thirtydayreset.core.designsystem.EnvelopeFlapShape
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import java.time.LocalDate

/** LT-01 Letters. Stateless. Always available, including letters-only mode. */
@Composable
fun LettersScreen(
    state: LettersUiState,
    onEvent: (LettersEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { MainTabBar(selected = MainTab.LETTERS, onSelect = { onEvent(LettersEvent.OpenTab(it)) }) },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (state) {
                LettersUiState.Loading -> Unit
                is LettersUiState.Content -> LettersContent(state, onEvent)
            }
        }
    }
    if (state is LettersUiState.Content) LettersSheetHost(state.sheet, onEvent)
}

@Composable
private fun LettersContent(
    state: LettersUiState.Content,
    onEvent: (LettersEvent) -> Unit,
) {
    val spacing = ResetTheme.spacing
    Column(
        modifier =
            Modifier
                .widthIn(max = spacing.contentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenMargin, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        if (state.blockingPaused) {
            WarnBanner(
                icon = HomeIcons.LockOpen,
                text = stringResource(R.string.global_blocking_off),
                actionLabel = stringResource(R.string.global_blocking_off_action),
                onAction = { onEvent(LettersEvent.TurnBlockingBackOn) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = stringResource(R.string.lt01_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (state.letter is LetterSection.Readable) {
                Text(
                    text = stringResource(R.string.lt01_after_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        state.letter?.let { LetterSectionCard(it, onEvent) }
        state.line?.let { LineCard(it, onChange = { onEvent(LettersEvent.OpenChangeLine) }) }
        if (state.earlier.isNotEmpty()) {
            Text(
                text = stringResource(R.string.lt01_earlier),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        state.earlier.forEach { LetterSectionCard(it, onEvent, earlier = true) }
        // TODO(M2): "Your reply" row and "Write a new letter" action after day 30 (D30-02..D30-04).
    }
}

@Composable
private fun LetterSectionCard(
    letter: LetterSection,
    onEvent: (LettersEvent) -> Unit,
    earlier: Boolean = false,
) {
    when (letter) {
        is LetterSection.Sealed ->
            SealedLetterCard(letter, onClick = { onEvent(LettersEvent.OpenSealedInfo(letter.opensOn.takeIf { earlier })) })
        is LetterSection.Readable ->
            LetterPreviewCard(
                title = stringResource(R.string.lt01_preview_title, HomeFormat.monthAndDay(letter.writtenOn, rememberLocale())),
                preview = letter.preview,
                modifier =
                    Modifier.clip(ResetShape.Letter).clickable(role = Role.Button) { onEvent(LettersEvent.OpenLetter(letter.id)) },
            )
    }
}

@Composable
private fun SealedLetterCard(
    letter: LetterSection.Sealed,
    onClick: () -> Unit,
) {
    val locale = rememberLocale()
    val description = stringResource(R.string.lt01_sealed_tb, HomeFormat.monthAndDay(letter.opensOn, locale))
    PaperCard(
        onClick = onClick,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
            modifier = Modifier.heightIn(min = 72.dp),
        ) {
            SealedEnvelope()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.lt01_sealed_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.lt01_sealed_opens,
                            letter.daysUntil,
                            HomeFormat.monthAndDay(letter.opensOn, locale),
                            letter.daysUntil,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Coral envelope with a mustard seal. No letter text is drawn, not even blurred. */
@Composable
internal fun SealedEnvelope(modifier: Modifier = Modifier) {
    val colors = ResetTheme.colors
    Box(modifier = modifier.size(width = 88.dp, height = 60.dp), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxSize().clip(ResetShape.Letter).background(colors.sticker))
        Box(
            Modifier
                .fillMaxWidth()
                .size(width = 88.dp, height = 34.dp)
                .clip(EnvelopeFlapShape())
                .background(colors.sticker.copy(alpha = 0.78f)),
        )
        Box(
            Modifier
                .padding(top = 22.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary),
        )
    }
}

@Composable
private fun LineCard(
    line: String,
    onChange: () -> Unit,
) {
    PaperCard {
        Text(
            text = stringResource(R.string.lt01_line_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = stringResource(R.string.lt01_line_quote, line),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = ResetTheme.spacing.xs),
        )
        TextButton(onClick = onChange, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
            Text(stringResource(R.string.lt01_line_change))
        }
    }
}

/** First lines of the letter on cream paper. Rules are drawn per text line so they follow the font size. */
@Composable
internal fun LetterPreviewCard(
    title: String,
    preview: String,
    modifier: Modifier = Modifier,
) {
    val colors = ResetTheme.colors
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Surface(shape = ResetShape.Letter, color = colors.letterPaper, shadowElevation = 1.dp, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, color = colors.onLetterPaper)
            Text(
                text = preview,
                style = ResetTheme.text.letterBody,
                color = colors.onLetterPaper,
                onTextLayout = { layout = it },
                modifier =
                    Modifier
                        .padding(top = ResetTheme.spacing.xs)
                        .drawBehind {
                            val result = layout ?: return@drawBehind
                            for (line in 0 until result.lineCount) {
                                val y = result.getLineBottom(line)
                                drawLine(colors.letterRule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            }
                        },
            )
        }
    }
}

// region Sheets

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LettersSheetHost(
    sheet: LettersSheet,
    onEvent: (LettersEvent) -> Unit,
) {
    if (sheet is LettersSheet.None) return
    ModalBottomSheet(
        onDismissRequest = { onEvent(LettersEvent.DismissSheet) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = ResetShape.BottomSheet,
        containerColor = ResetTheme.colors.sheetContainer,
        scrimColor = ResetTheme.colors.scrim,
    ) {
        when (sheet) {
            LettersSheet.None -> Unit
            is LettersSheet.SealedInfo ->
                SealedInfoSheetContent(onClose = { onEvent(LettersEvent.DismissSheet) }, earlierOpensOn = sheet.earlierOpensOn)
            is LettersSheet.ChangeLine -> ChangeLineSheetContent(sheet, onEvent)
        }
    }
}

@Composable
internal fun SealedInfoSheetContent(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    earlierOpensOn: LocalDate? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ResetTheme.spacing.xl, vertical = ResetTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
    ) {
        Text(
            text =
                earlierOpensOn?.let {
                    stringResource(R.string.lt01_sealed_sheet_earlier, HomeFormat.monthAndDay(it, rememberLocale()))
                } ?: stringResource(R.string.lt01_sealed_sheet),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.lt01_sealed_sheet_close))
        }
    }
}

@Composable
internal fun ChangeLineSheetContent(
    sheet: LettersSheet.ChangeLine,
    onEvent: (LettersEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = ResetTheme.spacing.xl, vertical = ResetTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.lt01_change_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.lt01_change_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = sheet.draft,
            onValueChange = { onEvent(LettersEvent.ChangeLineText(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.lt01_change_label)) },
            textStyle = ResetTheme.text.letterBody,
            supportingText = {
                Text(
                    text = stringResource(R.string.lt01_change_counter, sheet.draft.length, LINE_MAX_LENGTH),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            shape = MaterialTheme.shapes.medium,
            maxLines = 4,
        )
        Button(
            onClick = { onEvent(LettersEvent.SaveLine) },
            enabled = sheet.canSave && !sheet.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.lt01_change_save))
        }
    }
}

// endregion

// region Previews

private val opens: LocalDate = LocalDate.of(2027, 1, 31)
private const val SAMPLE_LINE = "I am doing this so my evenings feel like mine."
private const val SAMPLE_PREVIEW =
    "Dear me in January,\nTonight I'm starting thirty days without the scroll.\nI want my evenings back."

private fun sealed(
    sheet: LettersSheet = LettersSheet.None,
    blockingPaused: Boolean = false,
) = LettersUiState.Content(
    letter = LetterSection.Sealed(opensOn = opens, daysUntil = 12),
    line = SAMPLE_LINE,
    blockingPaused = blockingPaused,
    sheet = sheet,
)

private fun readable() =
    LettersUiState.Content(
        letter = LetterSection.Readable(writtenOn = LocalDate.of(2027, 1, 2), preview = SAMPLE_PREVIEW),
        line = SAMPLE_LINE,
        blockingPaused = false,
    )

@Preview(name = "Letters, sealed, day", widthDp = 380, heightDp = 700)
@Composable
private fun LettersSealedDayPreview() = ResetTheme(ThemeMode.Day) { LettersScreen(sealed(), {}) }

@Preview(name = "Letters, sealed, night", widthDp = 380, heightDp = 700)
@Composable
private fun LettersSealedNightPreview() = ResetTheme(ThemeMode.Night) { LettersScreen(sealed(), {}) }

@Preview(name = "Letters, sealed, blocking paused, night", widthDp = 380, heightDp = 800)
@Composable
private fun LettersBlockingPausedPreview() = ResetTheme(ThemeMode.Night) { LettersScreen(sealed(blockingPaused = true), {}) }

@Preview(name = "Letters, after day 30, day", widthDp = 380, heightDp = 800)
@Composable
private fun LettersReadableDayPreview() = ResetTheme(ThemeMode.Day) { LettersScreen(readable(), {}) }

@Preview(name = "Letters, after day 30, night", widthDp = 380, heightDp = 800)
@Composable
private fun LettersReadableNightPreview() = ResetTheme(ThemeMode.Night) { LettersScreen(readable(), {}) }

@Preview(name = "Letters, with an earlier letter, day", widthDp = 380, heightDp = 800)
@Composable
private fun LettersEarlierPreview() =
    ResetTheme(ThemeMode.Day) { LettersScreen(sealed().copy(earlier = listOfNotNull(readable().letter)), {}) }

@PreviewLightDark
@Composable
private fun EarlierSealedSheetPreview() =
    ResetTheme {
        Surface(color = ResetTheme.colors.sheetContainer) { SealedInfoSheetContent(onClose = {}, earlierOpensOn = opens) }
    }

@Preview(name = "Letters, with an earlier letter, night", widthDp = 380, heightDp = 800)
@Composable
private fun LettersEarlierNightPreview() =
    ResetTheme(ThemeMode.Night) { LettersScreen(sealed().copy(earlier = listOfNotNull(readable().letter)), {}) }

@Preview(name = "Letters, loading, day", widthDp = 380, heightDp = 400)
@Composable
private fun LettersLoadingPreview() = ResetTheme(ThemeMode.Day) { LettersScreen(LettersUiState.Loading, {}) }

@Preview(name = "Sealed sheet, night", widthDp = 380)
@Composable
private fun SealedSheetPreview() =
    ResetTheme(ThemeMode.Night) {
        Surface(color = ResetTheme.colors.sheetContainer) { SealedInfoSheetContent(onClose = {}) }
    }

@Preview(name = "Change line sheet, day", widthDp = 380)
@Composable
private fun ChangeLineSheetPreview() =
    ResetTheme(ThemeMode.Day) {
        Surface(color = ResetTheme.colors.sheetContainer) {
            ChangeLineSheetContent(LettersSheet.ChangeLine(draft = SAMPLE_LINE, canSave = true), {})
        }
    }

@Preview(name = "Change line sheet, night", widthDp = 380)
@Composable
private fun ChangeLineSheetNightPreview() =
    ResetTheme(ThemeMode.Night) {
        Surface(color = ResetTheme.colors.sheetContainer) {
            ChangeLineSheetContent(LettersSheet.ChangeLine(draft = "", canSave = false), {})
        }
    }

// endregion
