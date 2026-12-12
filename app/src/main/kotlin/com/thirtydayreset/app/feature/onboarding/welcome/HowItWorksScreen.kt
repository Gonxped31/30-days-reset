package com.thirtydayreset.app.feature.onboarding.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingIcons
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/** ON-02. A real sequence, so the three mechanics are numbered. */
@Composable
internal fun HowItWorksScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        onBack = onBack,
        bottomBar = { PrimaryAction(text = stringResource(R.string.on02_primary), onClick = onContinue) },
    ) {
        ScreenTitle(text = stringResource(R.string.on02_title), modifier = Modifier.padding(top = spacing.xs))
        Spacer(Modifier.height(spacing.lg))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ResetTheme.colors.paperCard,
        ) {
            Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.xxs)) {
                MechanicRow(1, OnboardingIcons.Apps, R.string.on02_item1_lead, R.string.on02_item1_rest)
                MechanicRow(2, OnboardingIcons.Sticker, R.string.on02_item2_lead, R.string.on02_item2_rest, stickerTint = true)
                MechanicRow(3, Glyphs.Mail, R.string.on02_item3_lead, R.string.on02_item3_rest)
            }
        }
        Spacer(Modifier.height(spacing.md))
        Text(
            text = stringResource(R.string.on02_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MechanicRow(
    number: Int,
    icon: ImageVector,
    leadRes: Int,
    restRes: Int,
    modifier: Modifier = Modifier,
    stickerTint: Boolean = false,
) {
    val spacing = ResetTheme.spacing
    val lead = stringResource(leadRes)
    val rest = stringResource(restRes)
    val text =
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(lead) }
            append(" ")
            append(rest)
        }
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(28.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (stickerTint) ResetTheme.colors.sticker else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp).clearAndSetSemantics { contentDescription = "" },
        )
    }
}

@DayNightPreviews
@Composable
private fun HowItWorksPreview() {
    ResetTheme { HowItWorksScreen(onBack = {}, onContinue = {}) }
}
