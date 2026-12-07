package com.thirtydayreset.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/*
 * Shapes: soft, cut-paper corners. Larger surfaces are rounder; the letter is nearly square
 * because real paper is. Source of truth: docs/design/design-system.md, section 6.
 */

val ResetShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp), // letter sheet, text fields, tooltips
        small = RoundedCornerShape(10.dp), // calendar cells, chips, badges
        medium = RoundedCornerShape(16.dp), // small cards, menus, snackbars
        large = RoundedCornerShape(20.dp), // cards (ResetCard default)
        extraLarge = RoundedCornerShape(28.dp), // bottom sheets, dialogs, recap card
    )

/** Named shapes used by app components, so feature code never hard-codes radii. */
object ResetShape {
    val Button = CircleShape // pill
    val Card = RoundedCornerShape(20.dp)
    val CalendarCell = RoundedCornerShape(10.dp)
    val StripCell = RoundedCornerShape(3.dp) // ThirtyDayStrip bars
    val Chip = RoundedCornerShape(10.dp)
    val Badge = RoundedCornerShape(8.dp)
    val Letter = RoundedCornerShape(6.dp)
    val RecapCard = RoundedCornerShape(24.dp)
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Sticker = CircleShape
    val Avatar = CircleShape
    val AppIcon = RoundedCornerShape(12.dp) // placeholder / blocked-app icon container
    val IconTile = RoundedCornerShape(18.dp) // 56dp icon tiles (disclosure shield, emergency key)
}

/**
 * Envelope flap (a downward-pointing triangle spanning the full width), used by the sealed-letter
 * and day-30 envelope. Draw the envelope body with [ResetShape.Letter] and this on top.
 * [depthFraction] is the flap height as a fraction of the shape's height.
 */
class EnvelopeFlapShape(
    private val depthFraction: Float = 1f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path =
            Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height * depthFraction.coerceIn(0f, 1f))
                close()
            }
        return Outline.Generic(path)
    }
}
