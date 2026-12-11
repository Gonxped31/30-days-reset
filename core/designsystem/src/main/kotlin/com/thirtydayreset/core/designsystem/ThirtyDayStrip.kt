package com.thirtydayreset.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** What one bar of the [ThirtyDayStrip] shows. The calendar's states, without a dependency on the data layer. */
enum class StripDayState { Kept, Missed, Today, Upcoming }

/**
 * Compact 30-day progress strip (design-system.md, "30-day calendar", compact variant): one slim bar
 * per program day in a single row, used on the block screen and the recap card.
 *
 * Kept bars are filled. Missed bars are short and outlined, so a missed day reads as a gap, not as
 * a failure. Today is a mustard ring on the lamp glow. Upcoming days are faint outlines.
 *
 * The strip is one TalkBack node. Pass a short [contentDescription] such as "15 days kept so far";
 * without one it is skipped by screen readers because the row is decorative next to a text label.
 */
@Composable
fun ThirtyDayStrip(
    days: List<StripDayState>,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val colors = ResetTheme.colors
    val gapDp = 3.dp
    val barHeightDp = 24.dp
    val missedHeightDp = 12.dp
    val strokeDp = 1.5.dp
    val todayStrokeDp = 2.dp
    val semanticsModifier =
        if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier
        }
    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(barHeightDp)
                .then(semanticsModifier),
    ) {
        if (days.isEmpty()) return@Canvas
        val gap = gapDp.toPx()
        val barWidth = (size.width - gap * (days.size - 1)) / days.size
        if (barWidth <= 0f) return@Canvas
        val radius = CornerRadius(minOf(3.dp.toPx(), barWidth / 2f))
        val full = barHeightDp.toPx()
        val short = missedHeightDp.toPx()
        days.forEachIndexed { index, state ->
            val left = index * (barWidth + gap)
            when (state) {
                StripDayState.Kept ->
                    drawRoundRect(
                        color = colors.dayKept,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, full),
                        cornerRadius = radius,
                    )
                StripDayState.Missed -> {
                    val stroke = strokeDp.toPx()
                    drawRoundRect(
                        color = colors.dayMissedOutline,
                        topLeft = Offset(left + stroke / 2f, full - short + stroke / 2f),
                        size = Size((barWidth - stroke).coerceAtLeast(0f), short - stroke),
                        cornerRadius = radius,
                        style = Stroke(width = stroke),
                    )
                }
                StripDayState.Today -> {
                    val stroke = todayStrokeDp.toPx()
                    drawRoundRect(
                        color = colors.lampGlow,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, full),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = colors.dayTodayRing,
                        topLeft = Offset(left + stroke / 2f, stroke / 2f),
                        size = Size((barWidth - stroke).coerceAtLeast(0f), full - stroke),
                        cornerRadius = radius,
                        style = Stroke(width = stroke),
                    )
                }
                StripDayState.Upcoming -> {
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        color = colors.dayFutureOutline,
                        topLeft = Offset(left + stroke / 2f, stroke / 2f),
                        size = Size((barWidth - stroke).coerceAtLeast(0f), full - stroke),
                        cornerRadius = radius,
                        style = Stroke(width = stroke),
                    )
                }
            }
        }
    }
}

private fun sampleDays(
    kept: Int,
    missed: Set<Int> = emptySet(),
): List<StripDayState> =
    List(30) { index ->
        when {
            index in missed -> StripDayState.Missed
            index < kept -> StripDayState.Kept
            index == kept -> StripDayState.Today
            else -> StripDayState.Upcoming
        }
    }

@Preview(name = "Strip, day 18, day", widthDp = 360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun StripDayPreview() {
    ResetTheme(themeMode = ThemeMode.Day) {
        androidx.compose.material3.Surface {
            ThirtyDayStrip(days = sampleDays(kept = 17, missed = setOf(3, 11)), contentDescription = "15 days kept so far")
        }
    }
}

@Preview(name = "Strip, day 18, night", widthDp = 360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StripNightPreview() {
    ResetTheme(themeMode = ThemeMode.Night) {
        androidx.compose.material3.Surface {
            ThirtyDayStrip(days = sampleDays(kept = 17, missed = setOf(3, 11)), contentDescription = "15 days kept so far")
        }
    }
}

@Preview(name = "Strip, day 1, night", widthDp = 360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StripDayOnePreview() {
    ResetTheme(themeMode = ThemeMode.Night) {
        androidx.compose.material3.Surface {
            ThirtyDayStrip(days = sampleDays(kept = 0))
        }
    }
}
