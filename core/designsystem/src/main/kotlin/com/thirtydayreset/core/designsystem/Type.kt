package com.thirtydayreset.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * Typography: Young Serif (display voice) + Manrope (UI text).
 * Source of truth: docs/design/design-system.md, section 4.
 *
 * FONT LOADING — RECOMMENDED: BUNDLE THE FONTS
 * The block screen must render instantly, offline, possibly on a cold start launched from an
 * Accessibility event. Downloadable fonts render in the fallback face until they arrive, which
 * would make the most important screen flash. Both families are SIL Open Font License 1.1, so
 * bundling is allowed (include OFL.txt in the app's open-source licenses screen).
 *
 * Files (from fonts.google.com > Download family; Manrope uses the files in the "static" folder):
 *   young_serif_regular.ttf      (YoungSerif-Regular.ttf)
 *   manrope_regular.ttf          (Manrope-Regular.ttf)    400
 *   manrope_medium.ttf           (Manrope-Medium.ttf)     500
 *   manrope_semibold.ttf         (Manrope-SemiBold.ttf)   600
 *   manrope_bold.ttf             (Manrope-Bold.ttf)       700
 *   manrope_extrabold.ttf        (Manrope-ExtraBold.ttf)  800
 * Approximate size cost: ~0.5 MB total. Subsetting to Latin + Latin Extended is optional.
 *
 * Bundled in core/designsystem/src/main/res/font/ (static TTFs from Google Fonts, OFL 1.1;
 * license texts in src/main/assets/licenses/). Show them on the open-source licenses screen.
 */

// ---------------------------------------------------------------------------
// Families (bundled)
// ---------------------------------------------------------------------------
val YoungSerif =
    FontFamily(
        Font(R.font.young_serif_regular, FontWeight.Normal),
    )

val Manrope =
    FontFamily(
        Font(R.font.manrope_regular, FontWeight.Normal),
        Font(R.font.manrope_medium, FontWeight.Medium),
        Font(R.font.manrope_semibold, FontWeight.SemiBold),
        Font(R.font.manrope_bold, FontWeight.Bold),
        Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
    )

// Downloadable fonts (Google Play services provider) are NOT wired up: the block screen must
// render instantly and offline, so the bundled files above are the only source. If that ever
// changes, see docs/design/design-system.md section 4 and add androidx.compose.ui:ui-text-google-fonts.

// ---------------------------------------------------------------------------
// Shared text settings
// ---------------------------------------------------------------------------

/** Trim nothing, center text in its line box, no legacy font padding: predictable vertical rhythm. */
private val ResetLineHeightStyle =
    LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun serif(
    size: Int,
    lineHeight: Int,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = YoungSerif,
    fontWeight = FontWeight.Normal, // Young Serif has a single weight: never request bold (no faux bold).
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = ResetLineHeightStyle,
    platformStyle = NoFontPadding,
)

private fun sans(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    tracking: Double,
) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = ResetLineHeightStyle,
    platformStyle = NoFontPadding,
)

// ---------------------------------------------------------------------------
// Material 3 type scale (all sp, so it follows the user's font size setting)
// ---------------------------------------------------------------------------
val ResetTypography =
    Typography(
        displayLarge = serif(57, 64, -0.25),
        displayMedium = serif(45, 52, -0.2),
        displaySmall = serif(36, 44, -0.1),
        headlineLarge = serif(32, 40),
        headlineMedium = serif(28, 36),
        headlineSmall = serif(24, 32),
        titleLarge = sans(20, 28, FontWeight.Bold, 0.0),
        titleMedium = sans(16, 24, FontWeight.Bold, 0.1),
        titleSmall = sans(14, 20, FontWeight.Bold, 0.1),
        // Body uses Medium (500): Manrope Regular reads thin on dark backgrounds and low-dpi screens.
        bodyLarge = sans(16, 24, FontWeight.Medium, 0.15),
        bodyMedium = sans(14, 21, FontWeight.Medium, 0.2),
        bodySmall = sans(12, 17, FontWeight.Medium, 0.3),
        // Buttons are 16sp (M3 default is 14sp) for a calmer, more tappable feel.
        labelLarge = sans(16, 20, FontWeight.Bold, 0.1),
        labelMedium = sans(12, 16, FontWeight.Bold, 0.3),
        labelSmall = sans(11, 16, FontWeight.Bold, 0.4),
    )

// ---------------------------------------------------------------------------
// App-specific styles (design-system.md 4, "Extra styles")
// ---------------------------------------------------------------------------
private const val TABULAR = "tnum"

@Immutable
data class ResetTextStyles(
    /** Block-screen quote from the user's letter. Step down to headlineMedium/Small if > 6 lines. */
    val quote: TextStyle = serif(32, 42),
    /** Letter body. Generous 32sp leading so ruled lines can sit under each line. */
    val letterBody: TextStyle = serif(18, 32),
    /** Number inside a calendar cell. */
    val calendarDay: TextStyle = sans(14, 16, FontWeight.ExtraBold, 0.0).copy(fontFeatureSettings = TABULAR),
    /** Small corner number on kept/missed cells. Hidden at fontScale >= 1.5. */
    val calendarCorner: TextStyle = sans(10, 12, FontWeight.ExtraBold, 0.0).copy(fontFeatureSettings = TABULAR),
    /** Unlock timer and emergency countdown. */
    val countdown: TextStyle = serif(44, 52).copy(fontFeatureSettings = TABULAR),
    /** Six-character invite code, shown as "K7M 2QX". */
    val inviteCode: TextStyle = sans(20, 28, FontWeight.Bold, 0.0).copy(letterSpacing = 0.14.em, fontFeatureSettings = TABULAR),
    /** Big numbers on the recap card. */
    val recapNumber: TextStyle = serif(76, 80, -0.5).copy(fontFeatureSettings = TABULAR),
)

val LocalResetTextStyles = staticCompositionLocalOf { ResetTextStyles() }
