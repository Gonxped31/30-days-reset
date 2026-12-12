package com.thirtydayreset.app.feature.onboarding.apps

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingIcons
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme

private const val SKELETON_ROWS = 6

/** ON-03 (Step 1 of 4). Stateless: everything comes in as [state], everything goes out as callbacks. */
@Composable
internal fun PickAppsScreen(
    state: PickAppsUiState,
    onQueryChange: (String) -> Unit,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    iconLoader: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        step = 1,
        onBack = onBack,
        scrollable = false,
        bottomBar = {
            if (state.showManyNote) {
                Text(
                    text = stringResource(R.string.on03_many_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = spacing.xs),
                )
            }
            Text(
                text = pluralStringResource(R.plurals.on03_picked, state.pickedCount, state.pickedCount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = spacing.xs),
            )
            PrimaryAction(
                text = stringResource(R.string.on03_continue),
                onClick = onContinue,
                enabled = state.canContinue,
                disabledDescription = stringResource(R.string.on03_continue_disabled_tb),
            )
        },
    ) {
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            item(key = "title") {
                ScreenTitle(text = stringResource(R.string.on03_title), modifier = Modifier.padding(top = spacing.xs))
            }
            item(key = "body") {
                Text(
                    text = stringResource(R.string.on03_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.xs),
                )
            }
            item(key = "search") {
                SearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    modifier = Modifier.padding(vertical = spacing.md),
                )
            }
            when {
                state.loading -> {
                    items(SKELETON_ROWS, key = { "skeleton-$it" }) { SkeletonRow(first = it == 0) }
                }
                state.searching -> {
                    item(key = "results-header") {
                        if (state.results.isEmpty()) {
                            Text(
                                text = stringResource(R.string.on03_no_match, state.query.trim()),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = spacing.md),
                            )
                        } else {
                            SectionHeader(pluralStringResource(R.plurals.on03_results, state.results.size, state.results.size))
                        }
                    }
                    appRows(state.results, "result", onToggle, iconLoader)
                }
                else -> {
                    if (state.suggested.isNotEmpty()) {
                        item(key = "suggested-header") { SectionHeader(stringResource(R.string.on03_section_suggested)) }
                        appRows(state.suggested, "suggested", onToggle, iconLoader)
                    }
                    if (state.all.isNotEmpty()) {
                        item(key = "all-header") { SectionHeader(stringResource(R.string.on03_section_all)) }
                        appRows(state.all, "all", onToggle, iconLoader)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.appRows(
    rows: List<AppRow>,
    section: String,
    onToggle: (String) -> Unit,
    iconLoader: suspend (String) -> ImageBitmap?,
) {
    items(rows, key = { "$section-${it.packageName}" }) { row ->
        AppRowItem(row = row, onToggle = { onToggle(row.packageName) }, iconLoader = iconLoader)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().heightIn(min = ResetTheme.spacing.buttonHeight),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        placeholder = { Text(stringResource(R.string.on03_search_placeholder)) },
        leadingIcon = { Icon(OnboardingIcons.Search, contentDescription = null) },
        trailingIcon =
            if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Glyphs.Close, contentDescription = stringResource(R.string.on03_clear_search_tb))
                    }
                }
            } else {
                null
            },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(top = ResetTheme.spacing.xs, bottom = ResetTheme.spacing.xxs).semantics { heading() },
    )
}

/** One app: icon, label and a checkbox. The whole row is the touch target. */
@Composable
private fun AppRowItem(
    row: AppRow,
    onToggle: () -> Unit,
    iconLoader: suspend (String) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .toggleable(value = row.picked, role = Role.Checkbox, onValueChange = { onToggle() })
                .padding(vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(row.packageName, iconLoader)
        Spacer(Modifier.width(spacing.md))
        Text(
            text = row.label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = row.picked, onCheckedChange = null)
    }
}

@Composable
private fun AppIcon(
    packageName: String,
    iconLoader: suspend (String) -> ImageBitmap?,
) {
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) { value = iconLoader(packageName) }
    val shape = ResetShape.AppIcon
    val loaded = icon
    if (loaded != null) {
        Image(painter = BitmapPainter(loaded), contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Box(Modifier.size(40.dp).background(ResetTheme.colors.skeleton, shape))
    }
}

/** A placeholder row while the app list loads. It only pulses when reduced motion is off. */
@Composable
private fun SkeletonRow(first: Boolean) {
    val spacing = ResetTheme.spacing
    val pulse =
        if (ResetTheme.reducedMotion) {
            1f
        } else {
            val transition = rememberInfiniteTransition(label = "skeleton")
            val alpha by transition.animateFloat(
                initialValue = 0.6f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
                label = "skeletonAlpha",
            )
            alpha
        }
    val loadingLabel = stringResource(R.string.on03_loading_tb)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .alpha(pulse)
                .then(if (first) Modifier.semantics { contentDescription = loadingLabel } else Modifier.semantics {}),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(ResetTheme.colors.skeleton, ResetShape.AppIcon))
        Spacer(Modifier.width(spacing.md))
        Box(Modifier.weight(1f).height(16.dp).background(ResetTheme.colors.skeleton, MaterialTheme.shapes.small))
        Spacer(Modifier.width(spacing.xl))
    }
}

// Previews --------------------------------------------------------------------------------------

private fun previewRow(
    label: String,
    picked: Boolean = false,
) = AppRow("preview.${label.lowercase()}", label, picked)

private val previewState =
    PickAppsUiState(
        loading = false,
        suggested = listOf(previewRow("TikTok", picked = true), previewRow("Instagram"), previewRow("YouTube")),
        all = listOf(previewRow("Calculator"), previewRow("Camera"), previewRow("Maps"), previewRow("Notes")),
        pickedCount = 1,
    )

@Composable
private fun PreviewHost(state: PickAppsUiState) {
    ResetTheme {
        PickAppsScreen(
            state = state,
            onQueryChange = {},
            onToggle = {},
            onContinue = {},
            onBack = {},
            iconLoader = { null },
        )
    }
}

@DayNightPreviews
@Composable
private fun PickAppsLoadingPreview() = PreviewHost(PickAppsUiState())

@DayNightPreviews
@Composable
private fun PickAppsContentPreview() = PreviewHost(previewState)

@DayNightPreviews
@Composable
private fun PickAppsNoneSuggestedPreview() = PreviewHost(previewState.copy(suggested = emptyList(), pickedCount = 0))

@DayNightPreviews
@Composable
private fun PickAppsSearchPreview() =
    PreviewHost(
        previewState.copy(
            query = "ca",
            suggested = emptyList(),
            all = emptyList(),
            results = listOf(previewRow("Calculator"), previewRow("Camera", picked = true)),
        ),
    )

@DayNightPreviews
@Composable
private fun PickAppsNoMatchPreview() =
    PreviewHost(previewState.copy(query = "zzz", suggested = emptyList(), all = emptyList(), results = emptyList()))

@DayNightPreviews
@Composable
private fun PickAppsManyPreview() = PreviewHost(previewState.copy(pickedCount = 9))
