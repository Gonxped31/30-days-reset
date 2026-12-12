package com.thirtydayreset.app.feature.pairing

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme

/** What the sticker illustration shows. */
internal enum class StickerMode {
    /** Static sticker: NFC off, or still checking. */
    Idle,

    /** Mustard arcs pulse outward while the phone waits for a tag. */
    Listening,

    /** Gives one press and gets a check badge. */
    Paired,
}

/**
 * The coral sticker: flat cut-paper circle with a faint inner ring (design-system 8). Decorative
 * for TalkBack: the status line next to it carries the information. With reduced motion the arcs
 * are drawn still and the press does not animate.
 */
@Composable
internal fun StickerGraphic(
    mode: StickerMode,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = ResetTheme.reducedMotion
    val motion = ResetTheme.motion
    val press = remember { Animatable(1f) }
    LaunchedEffect(mode, reducedMotion) {
        if (mode == StickerMode.Paired && !reducedMotion) {
            press.animateTo(1.08f, tween(motion.quickMillis))
            press.animateTo(1f, tween(motion.shortMillis))
        }
    }
    val phase =
        if (mode == StickerMode.Listening && !reducedMotion) {
            val transition = rememberInfiniteTransition(label = "sticker ripple")
            transition
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            tween(ResetTheme.motion.ripplePeriodMillis, easing = LinearEasing),
                            RepeatMode.Restart,
                        ),
                    label = "ripple phase",
                ).value
        } else {
            null
        }

    val stickerColor = ResetTheme.colors.sticker
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val arcColor = ResetTheme.colors.dayTodayRing

    Box(
        modifier = modifier.size(200.dp).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        if (mode == StickerMode.Listening) {
            Canvas(Modifier.size(200.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val base = size.minDimension * 0.3f
                repeat(ARC_COUNT) { i ->
                    val progress = phase?.let { (it + i / ARC_COUNT.toFloat()) % 1f } ?: (i / ARC_COUNT.toFloat())
                    val radius = base * (1.15f + 0.55f * progress)
                    val alpha = if (phase != null) 0.9f * (1f - progress) else 0.9f - 0.3f * i
                    drawArc(
                        color = arcColor.copy(alpha = alpha),
                        startAngle = -135f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
        Canvas(Modifier.size(104.dp).scale(press.value)) {
            drawCircle(stickerColor)
            drawCircle(ringColor, radius = size.minDimension * 0.25f, style = Stroke(width = 2.dp.toPx()))
        }
        if (mode == StickerMode.Paired) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .size(104.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Glyphs.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

private const val ARC_COUNT = 3

@DayNightPreviews
@Composable
private fun StickerGraphicPreview() {
    ResetTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.surface)) {
            StickerGraphic(StickerMode.Listening)
        }
    }
}
