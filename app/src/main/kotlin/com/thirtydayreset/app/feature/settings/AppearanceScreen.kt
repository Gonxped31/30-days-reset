package com.thirtydayreset.app.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.R
import com.thirtydayreset.core.designsystem.DarkResetColorScheme
import com.thirtydayreset.core.designsystem.LightResetColorScheme
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode

/** The name shown for [this] choice, on ST-10 and on the ST-01 row. */
@StringRes
internal fun ThemeMode.nameRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.st10_system
        ThemeMode.Day -> R.string.st10_day
        ThemeMode.Night -> R.string.st10_night
    }

@StringRes
private fun ThemeMode.bodyRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.st10_system_body
        ThemeMode.Day -> R.string.st10_day_body
        ThemeMode.Night -> R.string.st10_night_body
    }

@Composable
internal fun AppearanceRoute(
    viewModel: AppearanceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    AppearanceScreen(selected = selected, onSelect = viewModel::onSelect, onBack = onBack, modifier = modifier)
}

@Composable
internal fun AppearanceScreen(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.st01_theme_title), onBack = onBack, modifier = modifier) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
            ThemeMode.entries.forEach { mode ->
                ThemeOption(mode = mode, selected = mode == selected, onSelect = { onSelect(mode) })
            }
        }
        Text(
            text = stringResource(R.string.st10_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ThemeOption(
    mode: ThemeMode,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = ResetShape.Card,
        color = colors.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 72.dp).padding(ResetTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
        ) {
            Thumbnail(mode)
            Column(Modifier.weight(1f)) {
                Text(stringResource(mode.nameRes()), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Text(stringResource(mode.bodyRes()), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = null)
        }
    }
}

/** A tiny page in the real palette: day on the left, night on the right, both for "Match system". */
@Composable
private fun Thumbnail(mode: ThemeMode) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .size(width = 64.dp, height = 44.dp)
            .clip(shape),
    ) {
        if (mode != ThemeMode.Night) Swatch(LightResetColorScheme, Modifier.weight(1f))
        if (mode != ThemeMode.Day) Swatch(DarkResetColorScheme, Modifier.weight(1f))
    }
}

@Composable
private fun Swatch(
    scheme: ColorScheme,
    modifier: Modifier,
) {
    Box(modifier.fillMaxHeight().background(scheme.surface), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 20.dp, height = 4.dp).clip(CircleShape).background(scheme.onSurface))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.size(width = 12.dp, height = 4.dp).clip(CircleShape).background(scheme.primary))
        }
    }
}

@PreviewLightDark
@Composable
private fun AppearancePreview() {
    ResetTheme { Surface { AppearanceScreen(selected = ThemeMode.System, onSelect = {}, onBack = {}) } }
}

@PreviewLightDark
@Composable
private fun AppearanceNightPreview() {
    ResetTheme { Surface { AppearanceScreen(selected = ThemeMode.Night, onSelect = {}, onBack = {}) } }
}
