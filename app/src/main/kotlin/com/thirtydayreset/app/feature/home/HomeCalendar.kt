package com.thirtydayreset.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate

private const val COLUMNS = 6

/** "Your 30 days": range, grid of program days (not weekdays), legend. Tapping a cell opens HM-03. */
@Composable
internal fun CalendarCard(
    state: HomeUiState.Content,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = rememberLocale()
    val keptText = pluralStringResource(R.plurals.hm01_chip_kept, state.daysKept, state.daysKept)
    val missedCount = state.days.count { it == DayState.MISSED }
    val summary = stringResource(R.string.hm01_calendar_summary, state.currentDay, state.lengthDays, keptText, missedCount)
    PaperCard(modifier = modifier) {
        Text(
            text = stringResource(R.string.hm01_calendar_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text =
                stringResource(
                    R.string.hm01_calendar_range,
                    HomeFormat.shortDate(state.startDate, locale),
                    HomeFormat.shortDate(state.endDate, locale),
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(ResetTheme.spacing.sm))
        Column(
            modifier = Modifier.semantics { contentDescription = summary },
            verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.calendarGap),
        ) {
            state.days.chunked(COLUMNS).forEachIndexed { row, rowDays ->
                Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.calendarGap)) {
                    rowDays.forEachIndexed { column, dayState ->
                        val index = row * COLUMNS + column
                        DayCell(
                            number = index + 1,
                            state = dayState,
                            isToday = state.phase == HomePhase.ACTIVE && index == state.currentDay - 1,
                            onClick = { onOpenDay(state.startDate.plusDays(index.toLong())) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(COLUMNS - rowDays.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.size(ResetTheme.spacing.sm))
        Legend()
    }
}

@Composable
private fun DayCell(
    number: Int,
    state: DayState,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ResetTheme.colors
    val shape = ResetShape.CalendarCell
    val description =
        stringResource(
            when {
                isToday -> R.string.hm01_cell_today
                state == DayState.KEPT -> R.string.hm01_cell_kept
                state == DayState.MISSED -> R.string.hm01_cell_missed
                else -> R.string.hm01_cell_upcoming
            },
            number,
        )
    val showCorner = LocalDensity.current.fontScale < 1.5f
    val look =
        when {
            state == DayState.KEPT ->
                Modifier.background(colors.dayKept).let { if (isToday) it.border(2.5.dp, colors.dayTodayRing, shape) else it }
            state == DayState.MISSED ->
                Modifier.hatch(colors.dayMissedHatch).border(1.5.dp, colors.dayMissedOutline, shape)
            isToday -> Modifier.background(colors.lampGlow).border(2.5.dp, colors.dayTodayRing, shape)
            else -> Modifier.border(1.dp, colors.dayFutureOutline, shape)
        }
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(shape)
                .then(look)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when {
            state == DayState.KEPT -> {
                Icon(Glyphs.Check, contentDescription = null, tint = colors.onDayKept, modifier = Modifier.size(20.dp))
                if (showCorner) CornerNumber(number, colors.onDayKept)
            }
            state == DayState.MISSED -> {
                Icon(HomeIcons.Moon, contentDescription = null, tint = colors.dayMissedOutline, modifier = Modifier.size(20.dp))
                if (showCorner) CornerNumber(number, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            isToday ->
                Text(
                    text = number.toString(),
                    style = ResetTheme.text.calendarDay.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            else ->
                Text(
                    text = number.toString(),
                    style = ResetTheme.text.calendarDay,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
    }
}

@Composable
private fun BoxScope.CornerNumber(
    number: Int,
    color: Color,
) {
    Text(
        text = number.toString(),
        style = ResetTheme.text.calendarCorner,
        color = color,
        modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp),
    )
}

/** Diagonal hatch inside a missed cell. */
private fun Modifier.hatch(color: Color): Modifier =
    drawBehind {
        val step = 6.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            drawLine(color = color, start = Offset(x, size.height), end = Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
            x += step
        }
    }

@Composable
private fun Legend() {
    val colors = ResetTheme.colors
    val swatch = RoundedCornerShape(4.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(R.string.hm01_legend_kept) {
            Box(Modifier.size(14.dp).clip(swatch).background(colors.dayKept))
        }
        LegendItem(R.string.hm01_legend_missed) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(swatch)
                    .hatch(colors.dayMissedHatch)
                    .border(1.5.dp, colors.dayMissedOutline, swatch),
            )
        }
        LegendItem(R.string.hm01_legend_today) {
            Box(
                Modifier
                    .size(14.dp)
                    .clip(swatch)
                    .background(colors.lampGlow)
                    .border(2.dp, colors.dayTodayRing, swatch),
            )
        }
    }
}

@Composable
private fun LegendItem(
    label: Int,
    swatch: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        swatch()
        Spacer(Modifier.width(ResetTheme.spacing.xs))
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
