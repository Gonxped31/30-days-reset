package com.thirtydayreset.app.feature.block

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.emergency.HoursMinutes
import com.thirtydayreset.app.feature.emergency.KeyIcon
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.data.KeyKind
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/** BL-01. Stateless: [BlockRoute] owns the state, the NFC listener and the app icon. */
@Composable
fun BlockScreen(
    state: BlockUiState.Locked,
    appIcon: ImageBitmap?,
    onEvent: (BlockEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().lampGlow(ResetTheme.colors.lampGlow)) {
            BoxWithConstraints(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize()) {
                val minHeight = maxHeight
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier =
                            Modifier
                                .widthIn(max = spacing.contentMaxWidth)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .heightIn(min = minHeight)
                                    .padding(horizontal = spacing.ritualMargin, vertical = spacing.md),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BlockTop(state, appIcon)
                            BlockBottom(state, onEvent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockTop(
    state: BlockUiState.Locked,
    appIcon: ImageBitmap?,
) {
    val spacing = ResetTheme.spacing
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            AppIconTile(appIcon)
            Column {
                Text(
                    text =
                        state.appLabel?.let { stringResource(R.string.bl01_title, it) }
                            ?: stringResource(R.string.bl01_title_unknown_app),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                if (!state.keptBlocking) {
                    Text(
                        text = stringResource(R.string.bl01_day, state.day, state.lengthDays),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(spacing.xxl))
        if (state.timesUp) {
            Chip(text = stringResource(R.string.bl01_times_up))
            Spacer(Modifier.height(spacing.sm))
        }
        if (state.repeatedOpen) {
            RepeatedOpenCard()
            Spacer(Modifier.height(spacing.sm))
        }
        if (state.line != null) {
            Text(
                text = stringResource(R.string.bl01_letter_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(spacing.xs))
            Quote(stringResource(R.string.bl01_quote, state.line))
            Spacer(Modifier.height(spacing.xxl))
        }
        DayStrip(state.days)
        Spacer(Modifier.height(spacing.xs))
        Text(
            text = pluralStringResource(R.plurals.bl01_days_kept, state.daysKept, state.daysKept),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The quote steps down a size when it is long (design-system.md: more than six lines). */
@Composable
private fun Quote(text: String) {
    val styles: List<TextStyle> =
        listOf(
            ResetTheme.text.quote,
            MaterialTheme.typography.headlineMedium,
            MaterialTheme.typography.headlineSmall,
        )
    var level by remember(text) { mutableIntStateOf(0) }
    Text(
        text = text,
        style = styles[level],
        color = MaterialTheme.colorScheme.onBackground,
        onTextLayout = { layout ->
            if (layout.lineCount > MAX_QUOTE_LINES && level < styles.lastIndex) level += 1
        },
    )
}

@Composable
private fun BlockBottom(
    state: BlockUiState.Locked,
    onEvent: (BlockEvent) -> Unit,
) {
    val spacing = ResetTheme.spacing
    Column(modifier = Modifier.padding(top = spacing.xl), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        KeyCard(state, onEvent)
        FilledTonalButton(
            onClick = { onEvent(BlockEvent.BackToHome) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.buttonHeight),
        ) {
            Text(stringResource(R.string.bl01_back_home))
        }
        TextButton(
            onClick = { onEvent(BlockEvent.OpenEmergency) },
            modifier = Modifier.fillMaxWidth().heightIn(min = spacing.minTouchTarget),
        ) {
            Icon(imageVector = KeyIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(spacing.xs))
            Text(
                text =
                    state.emergencyWait?.let { stringResource(R.string.bl01_emergency_wait, it.hours, it.minutes) }
                        ?: stringResource(R.string.bl01_emergency),
            )
        }
    }
}

/** The sticker card: NFC prompt, wrong-tag line, NFC-off help, or the QR scan prompt. */
@Composable
private fun KeyCard(
    state: BlockUiState.Locked,
    onEvent: (BlockEvent) -> Unit,
) {
    val spacing = ResetTheme.spacing
    val qr = state.keyKind == KeyKind.QR_CODE
    val location = state.location
    Surface(color = ResetTheme.colors.paperCard, shape = ResetShape.Card, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.md), verticalAlignment = Alignment.CenterVertically) {
                StickerBadge()
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    Text(
                        text = stringResource(if (qr) R.string.bl01_qr_title else R.string.bl01_sticker_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text =
                            when {
                                !qr && !state.nfcOn -> stringResource(R.string.bl01_nfc_off)
                                qr && location != null -> stringResource(R.string.bl01_qr_body, location)
                                qr -> stringResource(R.string.bl01_qr_body_no_location)
                                location != null -> stringResource(R.string.bl01_sticker_body, location)
                                else -> stringResource(R.string.bl01_sticker_body_no_location)
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (qr) {
                SmallTonalButton(text = stringResource(R.string.bl01_scan_code), onClick = { onEvent(BlockEvent.ScanCode) })
            } else if (!state.nfcOn) {
                SmallTonalButton(text = stringResource(R.string.bl01_turn_on_nfc), onClick = { onEvent(BlockEvent.TurnOnNfc) })
            }
            if (state.showWrongKey) {
                Text(
                    text =
                        if (location != null) {
                            stringResource(R.string.bl01_wrong_tag, location)
                        } else {
                            stringResource(R.string.bl01_wrong_tag_no_location)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun SmallTonalButton(
    text: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

/** The coral sticker (52) inside a 64 dp ring. Decorative. */
@Composable
private fun StickerBadge() {
    Box(
        modifier =
            Modifier
                .size(64.dp)
                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), ResetShape.Sticker)
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(52.dp).background(ResetTheme.colors.sticker, ResetShape.Sticker))
    }
}

@Composable
private fun AppIconTile(appIcon: ImageBitmap?) {
    val tile = Modifier.size(40.dp).clearAndSetSemantics {}
    if (appIcon != null) {
        Image(bitmap = appIcon, contentDescription = null, modifier = tile)
    } else {
        Box(
            modifier = tile.background(MaterialTheme.colorScheme.surfaceContainerHigh, ResetShape.AppIcon),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Glyphs.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RepeatedOpenCard() {
    val spacing = ResetTheme.spacing
    Surface(color = ResetTheme.colors.paperCard, shape = ResetShape.Card, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = BlockIcons.Heart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = stringResource(R.string.bl01_repeated_open),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** A short status chip: mustard container, icon optional, always a word. */
@Composable
internal fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = ResetShape.Chip,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ResetTheme.spacing.sm, vertical = ResetTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Thirty slim bars, one per program day: kept filled, missed short and outlined, today ringed. Decorative. */
@Composable
private fun DayStrip(days: List<DayState>) {
    val colors = ResetTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().height(20.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            val bar = Modifier.weight(1f)
            when (day) {
                DayState.KEPT -> Box(bar.height(20.dp).background(colors.dayKept, ResetShape.StripCell))
                DayState.MISSED ->
                    Box(bar.height(10.dp).border(BorderStroke(1.dp, colors.dayMissedOutline), ResetShape.StripCell))
                DayState.TODAY ->
                    Box(bar.height(20.dp).border(BorderStroke(2.dp, colors.dayTodayRing), ResetShape.StripCell))
                DayState.UPCOMING ->
                    Box(bar.height(20.dp).border(BorderStroke(1.dp, colors.dayFutureOutline), ResetShape.StripCell))
            }
        }
    }
}

/** One soft lamp glow at the top of ritual screens (design-system.md: block, unlock, pairing, day 30). */
internal fun Modifier.lampGlow(glow: Color): Modifier =
    drawBehind {
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(glow, Color.Transparent),
                    center = Offset(size.width / 2f, 0f),
                    radius = size.width * 0.9f,
                ),
        )
    }

private const val MAX_QUOTE_LINES = 6

private val previewDays =
    List(30) { index ->
        when {
            index == 17 -> DayState.TODAY
            index > 17 -> DayState.UPCOMING
            index % 7 == 3 -> DayState.MISSED
            else -> DayState.KEPT
        }
    }

private fun previewState(
    keyKind: KeyKind = KeyKind.NFC_TAG,
    location: String? = "kitchen drawer",
    line: String? = "I want my evenings back.",
    nfcOn: Boolean = true,
    showWrongKey: Boolean = false,
    repeatedOpen: Boolean = false,
    timesUp: Boolean = false,
    emergencyWait: HoursMinutes? = null,
) = BlockUiState.Locked(
    appLabel = "Scrollgram",
    day = 18,
    lengthDays = 30,
    daysKept = 15,
    days = previewDays,
    line = line,
    keyKind = keyKind,
    location = location,
    nfcOn = nfcOn,
    wrongKeyCount = if (showWrongKey) 1 else 0,
    showWrongKey = showWrongKey,
    repeatedOpen = repeatedOpen,
    timesUp = timesUp,
    emergencyWait = emergencyWait,
)

@Preview(name = "Day", showBackground = true, widthDp = 390, heightDp = 820)
@Preview(name = "Night", showBackground = true, widthDp = 390, heightDp = 820, uiMode = Configuration.UI_MODE_NIGHT_YES)
private annotation class BlockDayAndNight

@BlockDayAndNight
@Composable
private fun BlockNfcPreview() {
    ResetTheme { BlockScreen(previewState(), appIcon = null, onEvent = {}) }
}

@BlockDayAndNight
@Composable
private fun BlockWrongTagPreview() {
    ResetTheme { BlockScreen(previewState(showWrongKey = true), appIcon = null, onEvent = {}) }
}

@BlockDayAndNight
@Composable
private fun BlockNfcOffPreview() {
    ResetTheme { BlockScreen(previewState(nfcOn = false), appIcon = null, onEvent = {}) }
}

@BlockDayAndNight
@Composable
private fun BlockQrPreview() {
    ResetTheme { BlockScreen(previewState(keyKind = KeyKind.QR_CODE), appIcon = null, onEvent = {}) }
}

@BlockDayAndNight
@Composable
private fun BlockRepeatedAndTimesUpPreview() {
    ResetTheme {
        BlockScreen(previewState(repeatedOpen = true, timesUp = true, emergencyWait = HoursMinutes(23, 41)), appIcon = null, onEvent = {})
    }
}

@BlockDayAndNight
@Composable
private fun BlockNoLineNoLocationPreview() {
    ResetTheme { BlockScreen(previewState(line = null, location = null), appIcon = null, onEvent = {}) }
}

@BlockDayAndNight
@Composable
private fun BlockKeptBlockingPreview() = ResetTheme { BlockScreen(previewState().copy(keptBlocking = true), appIcon = null, onEvent = {}) }

@BlockDayAndNight
@Composable
private fun BlockLongQuotePreview() {
    ResetTheme {
        BlockScreen(
            previewState(
                line = "I am done giving my evenings away to a feed that was built to keep me here. I want to read, cook, and sleep.",
            ),
            appIcon = null,
            onEvent = {},
        )
    }
}
