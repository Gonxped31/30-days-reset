package com.thirtydayreset.core.designsystem

import android.app.Activity
import android.database.ContentObserver
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/*
 * ResetTheme: wraps MaterialTheme with the 30-Day Reset color, type and shape systems, plus
 * app-specific tokens (extended colors, text styles, spacing, motion, reduced-motion flag).
 *
 * Usage (in MainActivity and BlockActivity, after enableEdgeToEdge()):
 *
 *     setContent {
 *         val mode by settings.themeMode.collectAsState(ThemeMode.System)
 *         ResetTheme(themeMode = mode) { AppNavHost() }
 *     }
 *
 * Read tokens in components through the ResetTheme object:
 *     ResetTheme.colors.dayKept, ResetTheme.text.quote, ResetTheme.spacing.lg,
 *     ResetTheme.motion.medium, ResetTheme.reducedMotion
 *
 * Dynamic color (Material You) is intentionally NOT supported: the palette is part of the
 * product's calm and its contrast is verified (design-system.md 3.4).
 */

enum class ThemeMode { System, Day, Night }

// ---------------------------------------------------------------------------
// Spacing (design-system.md 5) — 4dp grid
// ---------------------------------------------------------------------------
@Immutable
data class ResetSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp, // screen side margin (compact)
    val xl: Dp = 24.dp, // ritual-screen margin, section gaps
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
    val screenMargin: Dp = 20.dp,
    val ritualMargin: Dp = 24.dp,
    val contentMaxWidth: Dp = 560.dp,
    val minTouchTarget: Dp = 48.dp,
    val buttonHeight: Dp = 56.dp,
    val smallButtonHeight: Dp = 40.dp,
    val calendarGap: Dp = 8.dp,
    val calendarCellMin: Dp = 44.dp,
)

// ---------------------------------------------------------------------------
// Motion (design-system.md 9)
// ---------------------------------------------------------------------------
@Immutable
data class ResetMotion(
    val quickMillis: Int = 120,
    val shortMillis: Int = 200,
    val mediumMillis: Int = 320,
    val exitMillis: Int = 200,
    val longMillis: Int = 500,
    val ritualMillis: Int = 900,
    /** Sticker ripple loop period while NFC is listening. */
    val ripplePeriodMillis: Int = 1600,
    /** Crossfade used in place of choreography when reduced motion is on. */
    val reducedCrossfadeMillis: Int = 150,
    val standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    val emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f),
    val emphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f),
    val emphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f),
)

/**
 * True when the user turned on "Remove animations" (animator duration scale == 0).
 * Compose's own animations already follow the system scale; check this flag for custom
 * infinite animations (ripples, pulses, the timer ring) and for choreographed sequences
 * (letter seal, day 30), and swap them for static states or a short crossfade.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalResetSpacing = staticCompositionLocalOf { ResetSpacing() }
val LocalResetMotion = staticCompositionLocalOf { ResetMotion() }

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val resolver = context.contentResolver

    fun read(): Boolean = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    var reduced by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reduced = read()
                }
            }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

// ---------------------------------------------------------------------------
// Theme
// ---------------------------------------------------------------------------
@Composable
fun ResetTheme(
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val dark =
        when (themeMode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Day -> false
            ThemeMode.Night -> true
        }
    val colorScheme = if (dark) DarkResetColorScheme else LightResetColorScheme
    val extended = if (dark) DarkResetExtendedColors else LightResetExtendedColors
    val reducedMotion = rememberReducedMotion()

    // Edge-to-edge is enabled in the Activity (enableEdgeToEdge()). Here we only keep the
    // system bar icon color in step with an in-app theme override.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // The window shows through during screen transitions: match the theme so night never flashes light.
            window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalResetColors provides extended,
        LocalResetTextStyles provides ResetTextStyles(),
        LocalResetSpacing provides ResetSpacing(),
        LocalResetMotion provides ResetMotion(),
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ResetTypography,
            shapes = ResetShapes,
            content = content,
        )
    }
}

/** Convenience accessors, mirroring MaterialTheme.colorScheme etc. */
object ResetTheme {
    val colors: ResetExtendedColors
        @Composable @ReadOnlyComposable
        get() = LocalResetColors.current
    val text: ResetTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalResetTextStyles.current
    val spacing: ResetSpacing
        @Composable @ReadOnlyComposable
        get() = LocalResetSpacing.current
    val motion: ResetMotion
        @Composable @ReadOnlyComposable
        get() = LocalResetMotion.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalReducedMotion.current
}

/** Returns [millis], or 0 when reduced motion is on. For custom tweens that must disappear entirely. */
@Composable
@ReadOnlyComposable
fun motionMillis(millis: Int): Int = if (LocalReducedMotion.current) 0 else millis
