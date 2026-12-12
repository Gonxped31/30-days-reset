package com.thirtydayreset.app.feature.onboarding.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/** Day and night previews, so every state is checked in both. */
@Preview(name = "Day", showBackground = true, widthDp = 390, heightDp = 780)
@Preview(
    name = "Night",
    showBackground = true,
    widthDp = 390,
    heightDp = 780,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
internal annotation class DayNightPreviews

/** Number of onboarding steps that show the "Step n of 4" indicator (ON-03 to PERM-01). */
internal const val ONBOARDING_STEPS = 4

/**
 * Shared frame of the onboarding screens: back button and step indicator on top, scrolling content,
 * and the actions pinned to the bottom within thumb reach. Respects the system bars and keyboard.
 */
@Composable
internal fun OnboardingFrame(
    modifier: Modifier = Modifier,
    step: Int? = null,
    onBack: (() -> Unit)? = null,
    scrollable: Boolean = true,
    bottomBar: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = ResetTheme.spacing
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = spacing.contentMaxWidth)
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = spacing.minTouchTarget).padding(horizontal = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(spacing.minTouchTarget)) {
                        Icon(Glyphs.Back, contentDescription = stringResource(R.string.onboarding_back))
                    }
                } else {
                    Box(Modifier.size(spacing.minTouchTarget))
                }
                if (step != null) {
                    StepIndicator(step = step, modifier = Modifier.padding(start = spacing.xs))
                }
            }
            val contentModifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenMargin)
            Column(
                modifier = if (scrollable) contentModifier.verticalScroll(rememberScrollState()) else contentModifier,
                content = content,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = spacing.screenMargin,
                        ).padding(top = spacing.sm, bottom = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                content = bottomBar,
            )
        }
    }
}

/** "Step n of 4" with four bars: `primary` for done, `outlineVariant` for to do. */
@Composable
internal fun StepIndicator(
    step: Int,
    modifier: Modifier = Modifier,
    total: Int = ONBOARDING_STEPS,
) {
    val spacing = ResetTheme.spacing
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.onboarding_step_of, step, total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            repeat(total) { index ->
                Box(
                    Modifier
                        .size(width = 22.dp, height = 6.dp)
                        .background(
                            color = if (index < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(3.dp),
                        ),
                )
            }
        }
    }
}

/** A screen title: headlineMedium (onboarding titles), announced as a heading. */
@Composable
internal fun ScreenTitle(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
) {
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = textAlign,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * The one primary action of a screen. When disabled it still reads out why, through
 * [disabledDescription] (for example "Continue, pick at least one app").
 */
@Composable
internal fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledDescription: String? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ResetTheme.spacing.buttonHeight)
                .then(
                    if (!enabled && disabledDescription != null) {
                        Modifier.semantics { contentDescription = disabledDescription }
                    } else {
                        Modifier
                    },
                ),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A secondary, quiet action ("I have an invite code", "Write a different line"). */
@Composable
internal fun QuietAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
