package com.thirtydayreset.app.feature.permissions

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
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
 * The shared frame of the permission screens: surface ground (no lamp glow: these are not ritual
 * screens), an optional back button with the step label, a scrolling body and pinned [actions].
 */
@Composable
internal fun PermissionsScaffold(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backDescription: String = "",
    stepLabel: String? = null,
    actions: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = ResetTheme.spacing.contentMaxWidth)
                    .fillMaxSize()
                    .padding(horizontal = ResetTheme.spacing.screenMargin),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Glyphs.Back, contentDescription = backDescription)
                    }
                }
                if (stepLabel != null) {
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
            Column(modifier = Modifier.padding(vertical = ResetTheme.spacing.xs), content = actions)
        }
    }
}

@Composable
internal fun PrimaryAction(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** A 56 dp tile in sage with a decorative icon (design-system "IconTile"). */
@Composable
internal fun IconTile(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            modifier
                .size(56.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, ResetShape.IconTile),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
