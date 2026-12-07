package com.thirtydayreset.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * 30-Day Reset color tokens.
 * Source of truth: docs/design/design-system.md, section 3.
 * Every text/background pair used by components is listed there with its computed WCAG ratio.
 * Do not introduce new colors in feature code; add a token here and in the doc.
 */

// ---------------------------------------------------------------------------
// Brand palette (fixed)
// ---------------------------------------------------------------------------
object Brand {
    val Pine = Color(0xFF16302B) // night ground, day ink
    val Coral = Color(0xFFE9785A) // the sticker, kept days (night), illustrations
    val Cream = Color(0xFFF3E9D6) // night ink, day paper, letter paper
    val Mustard = Color(0xFFE5B94E) // the lamp: today ring, timer, highlights

    val LamplitCoral = Color(0xFFF29274) // dark primary: coral that passes AA on all dark containers
    val Terracotta = Color(0xFF9C3F27) // light primary: coral deepened for text on cream
}

// ---------------------------------------------------------------------------
// Light ("day") scheme
// ---------------------------------------------------------------------------
private val LightPrimary = Brand.Terracotta
private val LightOnPrimary = Color(0xFFFFF8F2)
private val LightPrimaryContainer = Brand.Coral
private val LightOnPrimaryContainer = Brand.Pine
private val LightSecondary = Color(0xFF45645C)
private val LightOnSecondary = Color(0xFFFFFFFF)
private val LightSecondaryContainer = Color(0xFFCFE6DC)
private val LightOnSecondaryContainer = Color(0xFF0F2E27)
private val LightTertiary = Color(0xFF765600)
private val LightOnTertiary = Color(0xFFFFFFFF)
private val LightTertiaryContainer = Brand.Mustard
private val LightOnTertiaryContainer = Brand.Pine
private val LightError = Color(0xFFB3261E)
private val LightOnError = Color(0xFFFFFFFF)
private val LightErrorContainer = Color(0xFFF9DEDC)
private val LightOnErrorContainer = Color(0xFF410E0B)
private val LightSurface = Color(0xFFF8F1E4)
private val LightOnSurface = Brand.Pine
private val LightOnSurfaceVariant = Color(0xFF46564F)
private val LightOutline = Color(0xFF6E7C75) // 3.16–4.24:1 on all light surfaces (non-text only)
private val LightOutlineVariant = Color(0xFFD3C6AE) // decorative dividers only
private val LightSurfaceContainerLowest = Color(0xFFFFFBF5)
private val LightSurfaceContainerLow = Color(0xFFF5EDDE)
private val LightSurfaceContainer = Brand.Cream
private val LightSurfaceContainerHigh = Color(0xFFEDE2CC)
private val LightSurfaceContainerHighest = Color(0xFFE7DAC1)
private val LightSurfaceDim = Color(0xFFE2D5BC)
private val LightSurfaceBright = Color(0xFFFFFBF5)

val LightResetColorScheme: ColorScheme =
    lightColorScheme(
        primary = LightPrimary,
        onPrimary = LightOnPrimary,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        inversePrimary = Brand.Coral,
        secondary = LightSecondary,
        onSecondary = LightOnSecondary,
        secondaryContainer = LightSecondaryContainer,
        onSecondaryContainer = LightOnSecondaryContainer,
        tertiary = LightTertiary,
        onTertiary = LightOnTertiary,
        tertiaryContainer = LightTertiaryContainer,
        onTertiaryContainer = LightOnTertiaryContainer,
        background = LightSurface,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceContainerHighest,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceTint = LightPrimary,
        inverseSurface = Brand.Pine,
        inverseOnSurface = Brand.Cream,
        error = LightError,
        onError = LightOnError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        scrim = Color(0xFF000000),
        surfaceBright = LightSurfaceBright,
        surfaceDim = LightSurfaceDim,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
    )

// ---------------------------------------------------------------------------
// Dark ("night") scheme — the signature theme
// ---------------------------------------------------------------------------
private val DarkPrimary = Brand.LamplitCoral
private val DarkOnPrimary = Brand.Pine
private val DarkPrimaryContainer = Color(0xFF7A3523)
private val DarkOnPrimaryContainer = Color(0xFFFFDBCF)
private val DarkSecondary = Color(0xFFA9CBBF)
private val DarkOnSecondary = Color(0xFF10302A)
private val DarkSecondaryContainer = Color(0xFF2F4F48)
private val DarkOnSecondaryContainer = Color(0xFFCDE9DF)
private val DarkTertiary = Brand.Mustard
private val DarkOnTertiary = Brand.Pine
private val DarkTertiaryContainer = Color(0xFF5A4400)
private val DarkOnTertiaryContainer = Color(0xFFFFE08F)
private val DarkError = Color(0xFFFFB4AB)
private val DarkOnError = Color(0xFF690005)
private val DarkErrorContainer = Color(0xFF93000A)
private val DarkOnErrorContainer = Color(0xFFFFDAD6)
private val DarkSurface = Brand.Pine
private val DarkOnSurface = Brand.Cream
private val DarkOnSurfaceVariant = Color(0xFFC9C2B0)
private val DarkOutline = Color(0xFF93A39B) // 4.03–6.15:1 on all dark surfaces
private val DarkOutlineVariant = Color(0xFF3B5852) // decorative dividers only
private val DarkSurfaceContainerLowest = Color(0xFF0F241F)
private val DarkSurfaceContainerLow = Color(0xFF19342F)
private val DarkSurfaceContainer = Color(0xFF1C3832)
private val DarkSurfaceContainerHigh = Color(0xFF203E38)
private val DarkSurfaceContainerHighest = Color(0xFF25443D)
private val DarkSurfaceDim = Color(0xFF122824)
private val DarkSurfaceBright = Color(0xFF2C4C45)

val DarkResetColorScheme: ColorScheme =
    darkColorScheme(
        primary = DarkPrimary,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        inversePrimary = Brand.Terracotta,
        secondary = DarkSecondary,
        onSecondary = DarkOnSecondary,
        secondaryContainer = DarkSecondaryContainer,
        onSecondaryContainer = DarkOnSecondaryContainer,
        tertiary = DarkTertiary,
        onTertiary = DarkOnTertiary,
        tertiaryContainer = DarkTertiaryContainer,
        onTertiaryContainer = DarkOnTertiaryContainer,
        background = DarkSurface,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceContainerHighest,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceTint = DarkPrimary,
        inverseSurface = Brand.Cream,
        inverseOnSurface = Brand.Pine,
        error = DarkError,
        onError = DarkOnError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        scrim = Color(0xFF000000),
        surfaceBright = DarkSurfaceBright,
        surfaceDim = DarkSurfaceDim,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
    )

// ---------------------------------------------------------------------------
// Extended, app-specific roles (design-system.md 3.3)
// ---------------------------------------------------------------------------
@Immutable
data class ResetExtendedColors(
    /** Default card fill: a lighter sheet by day, a lifted sheet by night. */
    val paperCard: Color,
    /** The NFC sticker in illustrations and prompts. Always brand coral. */
    val sticker: Color,
    /** Calendar: kept day fill and its check mark. */
    val dayKept: Color,
    val onDayKept: Color,
    /** Calendar: missed day outline (>= 3:1) and the diagonal hatch inside it. */
    val dayMissedOutline: Color,
    val dayMissedHatch: Color,
    /** Calendar: today's ring (the lamp). */
    val dayTodayRing: Color,
    /** Calendar: upcoming day outline. Decorative; the number carries the info. */
    val dayFutureOutline: Color,
    /** Radial glow on ritual screens only (block, unlock, pairing, day 30). */
    val lampGlow: Color,
    /** The letter is always cream paper with pine ink, in both themes. */
    val letterPaper: Color,
    val onLetterPaper: Color,
    val letterRule: Color,
    /** Opacity of the paper-grain overlay drawn on screen backgrounds. */
    val paperGrainAlpha: Float,
    /** Modal bottom sheet container (ModalBottomSheet containerColor). */
    val sheetContainer: Color,
    /** AlertDialog container. */
    val dialogContainer: Color,
    /** Scrim behind sheets and dialogs. */
    val scrim: Color,
    /** "Warn" banner (blocking off, battery restriction, payment pending): calm, not an error. */
    val warnContainer: Color,
    val onWarnContainer: Color,
    /** Skeleton placeholders while loading (no shimmer when reduced motion is on). */
    val skeleton: Color,
)

val LightResetExtendedColors =
    ResetExtendedColors(
        paperCard = LightSurfaceContainerLowest,
        sticker = Brand.Coral,
        dayKept = Brand.Terracotta,
        onDayKept = LightOnPrimary,
        dayMissedOutline = LightOutline,
        dayMissedHatch = LightSurfaceContainerHigh,
        dayTodayRing = LightTertiary,
        dayFutureOutline = LightOutlineVariant,
        lampGlow = Brand.Mustard.copy(alpha = 0.22f),
        letterPaper = LightSurfaceContainerLowest,
        onLetterPaper = Brand.Pine,
        letterRule = Brand.Pine.copy(alpha = 0.11f),
        paperGrainAlpha = 0.05f,
        sheetContainer = LightSurfaceContainerLowest,
        dialogContainer = LightSurfaceContainerLowest,
        scrim = Brand.Pine.copy(alpha = 0.38f),
        warnContainer = Color(0xFFFBEBC0), // onWarn 11.28:1
        onWarnContainer = Color(0xFF3D2D00),
        skeleton = LightSurfaceContainerHigh,
    )

val DarkResetExtendedColors =
    ResetExtendedColors(
        paperCard = DarkSurfaceContainer,
        sticker = Brand.Coral,
        dayKept = Brand.Coral,
        onDayKept = Brand.Pine,
        dayMissedOutline = DarkOutline,
        dayMissedHatch = DarkSurfaceContainerHigh,
        dayTodayRing = Brand.Mustard,
        dayFutureOutline = DarkOutlineVariant,
        lampGlow = Brand.Mustard.copy(alpha = 0.17f),
        letterPaper = Brand.Cream,
        onLetterPaper = Brand.Pine,
        letterRule = Brand.Pine.copy(alpha = 0.11f),
        paperGrainAlpha = 0.04f,
        sheetContainer = DarkSurfaceContainerLow,
        dialogContainer = DarkSurfaceContainerHigh,
        scrim = Color(0xFF050F0D).copy(alpha = 0.62f),
        warnContainer = DarkTertiaryContainer, // onWarn 7.21:1
        onWarnContainer = DarkOnTertiaryContainer,
        skeleton = Color(0xFF24433C),
    )

val LocalResetColors = staticCompositionLocalOf { LightResetExtendedColors }

// ---------------------------------------------------------------------------
// Glance widgets (design-system.md section 14). Widgets follow the system dark setting.
// Use with androidx.glance.color.ColorProvider(day = ..., night = ...).
// ---------------------------------------------------------------------------
object WidgetPalette {
    val backgroundDay = LightSurfaceContainerLowest
    val backgroundNight = Brand.Pine
    val textDay = Brand.Pine
    val textNight = Brand.Cream
    val subtextDay = LightOnSurfaceVariant
    val subtextNight = DarkOnSurfaceVariant
    val keptDay = Brand.Terracotta
    val keptNight = Brand.Coral
    val onKeptDay = LightOnPrimary
    val onKeptNight = Brand.Pine
    val todayRingDay = LightTertiary
    val todayRingNight = Brand.Mustard
    val upcomingDay = LightOutlineVariant
    val upcomingNight = DarkOutlineVariant
    val missedDay = LightOutline
    val missedNight = DarkOutline
    val buttonDay = LightPrimary
    val buttonNight = DarkPrimary
    val onButtonDay = LightOnPrimary
    val onButtonNight = DarkOnPrimary
    val chipDay = LightSecondaryContainer
    val chipNight = DarkSecondaryContainer
    val onChipDay = LightOnSecondaryContainer
    val onChipNight = DarkOnSecondaryContainer
}
