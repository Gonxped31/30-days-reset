package com.thirtydayreset.app.feature.onboarding.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The few icons the onboarding screens need that are not in the core Material icon set. */
internal object OnboardingIcons {
    /** Four rounded squares, for "apps". */
    val Apps: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "Apps",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                for ((x, y) in listOf(4f to 4f, 14f to 4f, 4f to 14f, 14f to 14f)) {
                    path(fill = SolidColor(Color.Black)) {
                        moveTo(x + 1.5f, y)
                        horizontalLineTo(x + 4.5f)
                        arcTo(1.5f, 1.5f, 0f, false, true, x + 6f, y + 1.5f)
                        verticalLineTo(y + 4.5f)
                        arcTo(1.5f, 1.5f, 0f, false, true, x + 4.5f, y + 6f)
                        horizontalLineTo(x + 1.5f)
                        arcTo(1.5f, 1.5f, 0f, false, true, x, y + 4.5f)
                        verticalLineTo(y + 1.5f)
                        arcTo(1.5f, 1.5f, 0f, false, true, x + 1.5f, y)
                        close()
                    }
                }
            }.build()
    }

    /** A solid dot, used inside the coral sticker icon. */
    val Sticker: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "Sticker",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(fill = SolidColor(Color.Black)) {
                    moveTo(12f, 3f)
                    arcTo(9f, 9f, 0f, true, true, 12f, 21f)
                    arcTo(9f, 9f, 0f, true, true, 12f, 3f)
                    close()
                }
            }.build()
    }

    // Standard 24 dp Material glyph outlines, drawn here because the extended icon set is not a dependency.
    val Back: ImageVector by lazy {
        glyph("Back", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z", autoMirror = true)
    }
    val Check: ImageVector by lazy { glyph("Check", "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z") }
    val Close: ImageVector by lazy {
        glyph("Close", "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
    }
    val Search: ImageVector by lazy {
        glyph(
            "Search",
            "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
        )
    }
    val Lock: ImageVector by lazy {
        glyph(
            "Lock",
            "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8H8.9V6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z",
        )
    }
    val Mail: ImageVector by lazy {
        glyph(
            "Mail",
            "M20,4L4,4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2L22,6c0,-1.1 -0.9,-2 -2,-2zM20,8l-8,5 -8,-5L4,6l8,5 8,-5v2z",
        )
    }

    private fun glyph(
        name: String,
        pathData: String,
        autoMirror: Boolean = false,
    ): ImageVector =
        ImageVector
            .Builder(
                name = name,
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
                autoMirror = autoMirror,
            ).addPath(addPathNodes(pathData), fill = SolidColor(Color.Black))
            .build()
}
