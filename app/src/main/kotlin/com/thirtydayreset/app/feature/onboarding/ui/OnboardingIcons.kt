package com.thirtydayreset.app.feature.onboarding.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.ui.glyph

/** Icons only the onboarding screens use. Shared ones are in Glyphs. */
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

    val Search =
        glyph(
            "Search",
            "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z",
        )
}
