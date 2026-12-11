package com.thirtydayreset.app.feature.onboarding.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.QuietAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.core.designsystem.ResetTheme

/** The invite the app was opened with: only what the link itself carries (see FR-05). */
internal data class WelcomeInvite(
    val inviterName: String,
    val groupName: String,
)

/** ON-01. */
internal data class WelcomeUiState(
    val invite: WelcomeInvite? = null,
    val termsUrl: String,
    val privacyUrl: String,
)

@Composable
internal fun WelcomeScreen(
    state: WelcomeUiState,
    onBegin: () -> Unit,
    onHaveInviteCode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    OnboardingFrame(
        modifier = modifier,
        bottomBar = {
            state.invite?.let { invite ->
                InviteCard(invite)
                Spacer(Modifier.height(spacing.xs))
            }
            LegalLine(state)
            Spacer(Modifier.height(spacing.xs))
            PrimaryAction(text = stringResource(R.string.on01_begin), onClick = onBegin)
            QuietAction(text = stringResource(R.string.on01_invite_code), onClick = onHaveInviteCode)
        },
    ) {
        WelcomeIllustration(Modifier.fillMaxWidth().padding(top = spacing.md).height(220.dp))
        Spacer(Modifier.height(spacing.xl))
        ScreenTitle(text = stringResource(R.string.on01_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(spacing.sm))
        Text(
            text = stringResource(R.string.on01_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InviteCard(
    invite: WelcomeInvite,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ResetTheme.colors.paperCard,
    ) {
        Text(
            text = stringResource(R.string.on01_invite_card, invite.inviterName, invite.groupName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(ResetTheme.spacing.md),
        )
    }
}

/** "For people 18 and over. By continuing, you agree to the Terms and Privacy Policy." with both links tappable. */
@Composable
private fun LegalLine(
    state: WelcomeUiState,
    modifier: Modifier = Modifier,
) {
    val terms = stringResource(R.string.on01_legal_terms)
    val privacy = stringResource(R.string.on01_legal_privacy)
    val template = stringResource(R.string.on01_legal, "\u0000", "\u0001")
    val linkStyle =
        TextLinkStyles(
            style =
                SpanStyle(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                ),
        )
    val text =
        remember(template, terms, privacy, state.termsUrl, state.privacyUrl, linkStyle) {
            buildAnnotatedString {
                // The template keeps the translated word order; the links replace two markers.
                var rest = template
                while (rest.isNotEmpty()) {
                    val next = rest.indexOfFirst { it == '\u0000' || it == '\u0001' }
                    if (next < 0) {
                        append(rest)
                        break
                    }
                    append(rest.substring(0, next))
                    if (rest[next] == '\u0000') {
                        withLink(LinkAnnotation.Url(state.termsUrl, linkStyle)) { append(terms) }
                    } else {
                        withLink(LinkAnnotation.Url(state.privacyUrl, linkStyle)) { append(privacy) }
                    }
                    rest = rest.substring(next + 1)
                }
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Cut-paper scene: a phone resting in an open drawer under lamp glow, a coral sticker on the drawer
 * front. Decorative, so it carries no description.
 */
@Composable
private fun WelcomeIllustration(modifier: Modifier = Modifier) {
    val colors = ResetTheme.colors
    val scheme = MaterialTheme.colorScheme
    val drawer = scheme.surfaceContainerHigh
    val inside = scheme.surfaceContainerLowest
    val phone = scheme.onSurface
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Lamp glow.
        drawCircle(
            brush =
                Brush.radialGradient(
                    listOf(colors.lampGlow, Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.18f),
                    radius =
                        h * 0.75f,
                ),
            radius = h * 0.75f,
            center = Offset(w * 0.78f, h * 0.18f),
        )
        // Open drawer: the inside, then the front panel.
        val drawerW = w * 0.82f
        val left = (w - drawerW) / 2f
        drawRoundRect(inside, Offset(left, h * 0.38f), Size(drawerW, h * 0.3f), CornerRadius(14.dp.toPx()))
        // Phone resting in the drawer.
        drawRoundRect(phone.copy(alpha = 0.9f), Offset(w * 0.34f, h * 0.3f), Size(w * 0.32f, h * 0.2f), CornerRadius(10.dp.toPx()))
        drawRoundRect(inside, Offset(w * 0.36f, h * 0.33f), Size(w * 0.28f, h * 0.14f), CornerRadius(6.dp.toPx()))
        drawRoundRect(drawer, Offset(left, h * 0.52f), Size(drawerW, h * 0.4f), CornerRadius(18.dp.toPx()))
        // Handle and the coral sticker.
        drawRoundRect(scheme.outline, Offset(w * 0.4f, h * 0.58f), Size(w * 0.2f, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        drawCircle(colors.sticker, radius = 22.dp.toPx(), center = Offset(w * 0.5f, h * 0.76f))
    }
}

@DayNightPreviews
@Composable
private fun WelcomePreview() {
    ResetTheme {
        WelcomeScreen(
            state = WelcomeUiState(termsUrl = "https://example.invalid/terms", privacyUrl = "https://example.invalid/privacy"),
            onBegin = {},
            onHaveInviteCode = {},
        )
    }
}

@DayNightPreviews
@Composable
private fun WelcomeInvitedPreview() {
    ResetTheme {
        WelcomeScreen(
            state =
                WelcomeUiState(
                    invite = WelcomeInvite(inviterName = "Mia", groupName = "The Night Owls"),
                    termsUrl = "https://example.invalid/terms",
                    privacyUrl = "https://example.invalid/privacy",
                ),
            onBegin = {},
            onHaveInviteCode = {},
        )
    }
}
