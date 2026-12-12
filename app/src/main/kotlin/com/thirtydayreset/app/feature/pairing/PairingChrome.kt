package com.thirtydayreset.app.feature.pairing

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/** Day and night previews for every state, as the compose-screen workflow asks. */
@Preview(name = "Day", showBackground = true, widthDp = 360, heightDp = 780)
@Preview(
    name = "Night",
    showBackground = true,
    widthDp = 360,
    heightDp = 780,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
annotation class DayNightPreviews

/**
 * The shared frame of the pairing screens: surface ground, the one lamp glow of a ritual screen at
 * the top, a back button, the step label, a scrolling body and pinned [actions], capped at the content width.
 */
@Composable
internal fun PairingScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val glow = ResetTheme.colors.lampGlow
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(glow, glow.copy(alpha = 0f)),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.width * 0.9f,
                        ),
                    )
                }.statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = ResetTheme.spacing.contentMaxWidth)
                    .fillMaxSize()
                    .padding(horizontal = ResetTheme.spacing.ritualMargin),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Glyphs.Back,
                        contentDescription = stringResource(R.string.on05_back),
                    )
                }
                Text(
                    text = stringResource(R.string.on05_step),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
            Column(modifier = Modifier.padding(vertical = ResetTheme.spacing.xs), content = actions)
        }
    }
}
