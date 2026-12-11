package com.thirtydayreset.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

/** Card on the page: `paperCard` fill, radius 20, padding 16, level-1 depth. Clickable when it navigates. */
@Composable
internal fun PaperCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ResetTheme.colors
    val inner: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(ResetTheme.spacing.md), content = content)
    }
    if (onClick == null) {
        Surface(modifier = modifier, shape = ResetShape.Card, color = colors.paperCard, shadowElevation = 1.dp, content = inner)
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = ResetShape.Card,
            color = colors.paperCard,
            shadowElevation = 1.dp,
            content = inner,
        )
    }
}

/** Icon, a primary line and an optional second line. The shared layout of the status and letter cards. */
@Composable
internal fun IconTextRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (body != null) {
                Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/** Status chip: radius 10, labelMedium, always an icon and a word. */
@Composable
internal fun StatusChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier, shape = ResetShape.Chip, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(
            modifier = Modifier.padding(horizontal = ResetTheme.spacing.sm, vertical = ResetTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(16.dp),
            )
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

/** Banner: full width, radius 16, icon, one sentence and one action. Calm "warn" tone. */
@Composable
internal fun WarnBanner(
    icon: ImageVector,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ResetTheme.colors
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.warnContainer) {
        Column(modifier = Modifier.padding(start = ResetTheme.spacing.md, top = ResetTheme.spacing.sm, end = ResetTheme.spacing.xs)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
                modifier = Modifier.padding(end = ResetTheme.spacing.sm),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = colors.onWarnContainer, modifier = Modifier.size(24.dp))
                Text(text = text, style = MaterialTheme.typography.bodyMedium, color = colors.onWarnContainer)
            }
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget),
            ) {
                Text(
                    text = actionLabel,
                    color = colors.onWarnContainer,
                    style = MaterialTheme.typography.labelLarge,
                    textDecoration = TextDecoration.Underline,
                )
            }
        }
    }
}
