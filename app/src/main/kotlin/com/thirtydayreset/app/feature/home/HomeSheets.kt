package com.thirtydayreset.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.data.CheckInMood
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import kotlinx.coroutines.delay

private const val CONFIRMATION_MILLIS = 1_500L

/** Hosts HM-02 and HM-03. The content composables below are what previews and tests render. */
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSheetHost(
    sheet: HomeSheet,
    onEvent: (HomeEvent) -> Unit,
) {
    if (sheet is HomeSheet.None) return
    ModalBottomSheet(
        onDismissRequest = { onEvent(HomeEvent.DismissSheet) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = ResetShape.BottomSheet,
        containerColor = ResetTheme.colors.sheetContainer,
        scrimColor = ResetTheme.colors.scrim,
    ) {
        when (sheet) {
            HomeSheet.None -> Unit
            is HomeSheet.CheckIn -> CheckInSheetContent(sheet, onEvent)
            is HomeSheet.DayDetail -> DayDetailSheetContent(sheet, onEvent)
        }
    }
}

// region HM-02

@Composable
internal fun CheckInSheetContent(
    sheet: HomeSheet.CheckIn,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val confirmation = sheet.confirmation
    if (confirmation != null) {
        ConfirmationContent(confirmation, onEvent, modifier)
        return
    }
    val locale = rememberLocale()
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
            text = stringResource(R.string.hm02_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.hm02_subtitle, sheet.dayNumber, HomeFormat.weekdayAndDate(sheet.date, locale)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MoodOption(CheckInMood.KEPT, R.string.hm02_option_kept, Glyphs.Check, sheet.mood, onEvent)
        MoodOption(CheckInMood.MOSTLY, R.string.hm02_option_mostly, HomeIcons.HalfCircle, sheet.mood, onEvent)
        MoodOption(CheckInMood.MISSED, R.string.hm02_option_missed, HomeIcons.Moon, sheet.mood, onEvent)
        OutlinedTextField(
            value = sheet.note,
            onValueChange = { onEvent(HomeEvent.ChangeNote(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.hm02_note_label)) },
            placeholder = { Text(stringResource(R.string.hm02_note_placeholder)) },
            supportingText = {
                Text(
                    text = stringResource(R.string.hm02_note_counter, sheet.note.length, NOTE_MAX_LENGTH),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            shape = MaterialTheme.shapes.medium,
            maxLines = 3,
        )
        Button(
            onClick = { onEvent(HomeEvent.SubmitCheckIn) },
            enabled = sheet.canSubmit,
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.hm02_submit))
        }
    }
}

@Composable
private fun MoodOption(
    mood: CheckInMood,
    label: Int,
    icon: ImageVector,
    selected: CheckInMood?,
    onEvent: (HomeEvent) -> Unit,
) {
    val isSelected = mood == selected
    val shape = MaterialTheme.shapes.medium
    val border =
        if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
    Surface(
        shape = shape,
        color = ResetTheme.colors.paperCard,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .then(border)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onEvent(HomeEvent.SelectMood(mood)) }),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ResetTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            RadioButton(selected = isSelected, onClick = null)
        }
    }
}

@Composable
private fun ConfirmationContent(
    confirmation: CheckInConfirmation,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(confirmation) {
        delay(CONFIRMATION_MILLIS)
        onEvent(HomeEvent.DismissSheet)
    }
    val (icon, title, body) =
        when (confirmation.mood) {
            CheckInMood.KEPT ->
                Triple(
                    Glyphs.Check,
                    stringResource(R.string.hm02_done_kept_title, confirmation.dayNumber),
                    stringResource(R.string.hm02_done_kept_body, confirmation.daysKept),
                )
            CheckInMood.MOSTLY ->
                Triple(
                    HomeIcons.HalfCircle,
                    stringResource(R.string.hm02_done_mostly_title),
                    stringResource(R.string.hm02_done_mostly_body),
                )
            CheckInMood.MISSED ->
                Triple(HomeIcons.Moon, stringResource(R.string.hm02_done_missed_title), stringResource(R.string.hm02_done_missed_body))
        }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ResetTheme.spacing.xl, vertical = ResetTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Box(
            modifier = Modifier.size(88.dp).background(ResetTheme.colors.lampGlow, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(40.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(ResetTheme.spacing.xs))
        Button(
            onClick = { onEvent(HomeEvent.DismissSheet) },
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.hm02_done_action))
        }
    }
}

// endregion

// region HM-03

@Composable
internal fun DayDetailSheetContent(
    sheet: HomeSheet.DayDetail,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = rememberLocale()
    val future = sheet.state == DayState.UPCOMING
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = ResetTheme.spacing.xl, vertical = ResetTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md)) {
            DaySwatch(sheet.state)
            Column {
                Text(
                    text = stringResource(R.string.hm03_day, sheet.dayNumber),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = HomeFormat.weekdayAndDate(sheet.date, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (future) {
            Text(
                text = stringResource(R.string.hm03_future, sheet.dayNumber, HomeFormat.weekdayAndDate(sheet.date, locale)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val statusIcon =
                when (sheet.state) {
                    DayState.KEPT -> Glyphs.Check
                    DayState.MISSED -> HomeIcons.Moon
                    else -> HomeIcons.Today
                }
            val statusLabel =
                when (sheet.state) {
                    DayState.KEPT -> R.string.hm03_status_kept
                    DayState.MISSED -> R.string.hm03_status_missed
                    else -> R.string.hm03_status_not_yet
                }
            IconTextRow(
                icon = statusIcon,
                title = stringResource(statusLabel),
                body = sheet.checkedInAtMs?.let { stringResource(R.string.hm03_checked_in_at, rememberTimeText(it)) },
                iconTint =
                    if (sheet.state ==
                        DayState.KEPT
                    ) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
            sheet.note?.let { note ->
                Column {
                    Text(
                        text = stringResource(R.string.hm03_note_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = note, style = ResetTheme.text.letterBody, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (sheet.canChange) {
            OutlinedButton(
                onClick = { onEvent(HomeEvent.ChangeCheckIn(sheet.date)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
            ) {
                Text(stringResource(R.string.hm03_change))
            }
        }
        TextButton(
            onClick = { onEvent(HomeEvent.DismissSheet) },
            modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.hm03_close))
        }
    }
}

/** The day's cell, drawn bigger. */
@Composable
private fun DaySwatch(state: DayState) {
    val colors = ResetTheme.colors
    val shape = ResetShape.CalendarCell
    val look =
        when (state) {
            DayState.KEPT -> Modifier.background(colors.dayKept, shape)
            DayState.MISSED -> Modifier.border(1.5.dp, colors.dayMissedOutline, shape)
            DayState.TODAY -> Modifier.background(colors.lampGlow, shape).border(2.5.dp, colors.dayTodayRing, shape)
            DayState.UPCOMING -> Modifier.border(1.dp, colors.dayFutureOutline, shape)
        }
    Box(modifier = Modifier.size(56.dp).then(look), contentAlignment = Alignment.Center) {
        when (state) {
            DayState.KEPT -> Icon(Glyphs.Check, contentDescription = null, tint = colors.onDayKept, modifier = Modifier.size(28.dp))
            DayState.MISSED ->
                Icon(
                    HomeIcons.Moon,
                    contentDescription = null,
                    tint = colors.dayMissedOutline,
                    modifier = Modifier.size(28.dp),
                )
            else -> Unit
        }
    }
}

// endregion
