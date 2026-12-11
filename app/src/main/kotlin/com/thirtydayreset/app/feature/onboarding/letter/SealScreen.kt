package com.thirtydayreset.app.feature.onboarding.letter

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.onboarding.ui.DayNightPreviews
import com.thirtydayreset.app.feature.onboarding.ui.OnboardingFrame
import com.thirtydayreset.app.feature.onboarding.ui.PrimaryAction
import com.thirtydayreset.app.feature.onboarding.ui.ScreenTitle
import com.thirtydayreset.core.designsystem.Brand
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate

/** ON-09. The ritual moment: the sheet folds into the coral envelope and the mustard seal stamps. */
@Composable
internal fun SealScreen(
    state: SealUiState,
    onContinue: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ResetTheme.spacing
    val sealed = state as? SealUiState.Sealed
    OnboardingFrame(
        modifier = modifier,
        bottomBar = {
            when (state) {
                is SealUiState.Sealed -> PrimaryAction(text = stringResource(R.string.on09_continue), onClick = onContinue)
                SealUiState.Failed -> PrimaryAction(text = stringResource(R.string.on09_retry), onClick = onRetry)
                SealUiState.Sealing -> PrimaryAction(text = stringResource(R.string.on09_continue), onClick = onContinue, enabled = false)
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SealedEnvelope(sealed = sealed != null)
            Spacer(Modifier.height(spacing.xxl))
            if (state == SealUiState.Failed) {
                Text(
                    text = stringResource(R.string.on09_error),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            } else {
                // The title and body stay empty until the letter is really saved, so they never promise too early.
                val date = sealed?.unlockOn
                if (date != null) {
                    ScreenTitle(
                        text = stringResource(R.string.on09_title, rememberLongDate(date)),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.on09_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = spacing.sm),
                    )
                }
            }
        }
    }
}

/**
 * The envelope. Once [sealed] turns true the sheet slides in, the flap closes and the seal stamps
 * over 900 ms. With reduced motion it simply fades from the open envelope to the sealed one.
 */
@Composable
private fun SealedEnvelope(
    sealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = ResetTheme.motion
    val reduced = ResetTheme.reducedMotion
    val progress = remember { Animatable(0f) }
    LaunchedEffect(sealed, reduced) {
        if (!sealed) {
            progress.snapTo(0f)
        } else if (reduced) {
            progress.animateTo(1f, tween(motion.reducedCrossfadeMillis))
        } else {
            progress.animateTo(1f, tween(motion.ritualMillis, easing = motion.emphasized))
        }
    }
    val back = lerp(ResetTheme.colors.sticker, Color.Black, 0.18f)
    val front = ResetTheme.colors.sticker
    val flapColor = lerp(ResetTheme.colors.sticker, Color.Black, 0.08f)
    val paper = ResetTheme.colors.letterPaper
    val rule = ResetTheme.colors.letterRule
    val sealColor = Brand.Mustard
    val description = stringResource(R.string.on09_envelope_tb)

    Canvas(modifier = modifier.fillMaxWidth().height(240.dp).semantics { contentDescription = description }) {
        val p = progress.value
        val envW = size.width * 0.74f
        val envH = envW * 0.66f
        val left = (size.width - envW) / 2f
        val top = size.height - envH - 8.dp.toPx()
        val corner = CornerRadius(8.dp.toPx())
        val animated = !reduced

        // Phase 1 (0 to .5): the sheet slides into the envelope. Phase 2 (.5 to .85): the flap closes.
        // Phase 3 (.85 to 1): the seal stamps. Reduced motion shows the final state faded in.
        val slide = if (animated) (p / 0.5f).coerceIn(0f, 1f) else 1f
        val flap = if (animated) ((p - 0.5f) / 0.35f).coerceIn(0f, 1f) else 1f
        val stamp = if (animated) ((p - 0.85f) / 0.15f).coerceIn(0f, 1f) else 1f
        val alpha = if (animated) 1f else p

        // Envelope back.
        drawRoundRect(back.copy(alpha = alpha), Offset(left, top), Size(envW, envH), corner)

        // The letter sheet.
        val sheetW = envW * 0.84f
        val sheetH = envH * 0.9f
        val sheetTop = lerp(top - sheetH * 0.95f, top + envH * 0.1f, slide)
        if (animated || p < 1f) {
            drawRoundRect(paper, Offset(left + (envW - sheetW) / 2f, sheetTop), Size(sheetW, sheetH), CornerRadius(3.dp.toPx()))
            var y = sheetTop + 18.dp.toPx()
            while (y < sheetTop + sheetH - 6.dp.toPx()) {
                drawLine(rule, Offset(left + envW * 0.14f, y), Offset(left + envW * 0.86f, y), strokeWidth = 1.5.dp.toPx())
                y += 14.dp.toPx()
            }
        }

        // Front pocket covers the lower part of the sheet.
        drawRoundRect(front.copy(alpha = alpha), Offset(left, top + envH * 0.3f), Size(envW, envH * 0.7f), corner)

        // Flap: from pointing up (open) to pointing down (closed).
        val tipY = top + envH * 0.62f * (-1f + 2f * flap)
        val flapPath =
            Path().apply {
                moveTo(left, top)
                lineTo(left + envW, top)
                lineTo(left + envW / 2f, tipY)
                close()
            }
        drawPath(flapPath, flapColor.copy(alpha = alpha))

        // Seal.
        if (stamp > 0f) {
            val radius = 22.dp.toPx() * (if (stamp < 0.6f) stamp / 0.6f * 1.2f else 1.2f - (stamp - 0.6f) / 0.4f * 0.2f)
            drawCircle(sealColor.copy(alpha = alpha), radius, Offset(left + envW / 2f, top + envH * 0.62f))
        }
    }
}

// Previews --------------------------------------------------------------------------------------

@Composable
private fun PreviewHost(state: SealUiState) {
    ResetTheme { SealScreen(state = state, onContinue = {}, onRetry = {}) }
}

@DayNightPreviews
@Composable
private fun SealSealedPreview() = PreviewHost(SealUiState.Sealed(LocalDate.of(2027, 1, 8)))

@DayNightPreviews
@Composable
private fun SealSealingPreview() = PreviewHost(SealUiState.Sealing)

@DayNightPreviews
@Composable
private fun SealFailedPreview() = PreviewHost(SealUiState.Failed)
