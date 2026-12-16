package com.thirtydayreset.app.feature.day30

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.thirtydayreset.app.R
import com.thirtydayreset.core.data.DayState
import com.thirtydayreset.core.designsystem.Brand
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.thirtydayreset.core.designsystem.R as DesignR

/** The two shapes of the recap card. */
enum class RecapFormat(
    val width: Int,
    val height: Int,
) {
    STORY(1080, 1920),
    SQUARE(1080, 1080),
}

/** A square on the card, in pixels. */
internal data class Cell(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    fun toRectF() = RectF(left, top, right, bottom)
}

/** Where each of the 30 calendar cells goes. Pure, so it can be tested without a canvas. */
internal object RecapLayout {
    const val COLUMNS = 6

    /** Cell squares for [count] days in a grid [COLUMNS] wide, centred on [width], starting at [top]. */
    fun cells(
        count: Int,
        width: Float,
        top: Float,
        cell: Float,
        gap: Float,
    ): List<Cell> {
        val rows = (count + COLUMNS - 1) / COLUMNS
        val gridWidth = COLUMNS * cell + (COLUMNS - 1) * gap
        val left = (width - gridWidth) / 2f
        return List(count) { i ->
            val col = i % COLUMNS
            val row = i / COLUMNS
            check(row < rows)
            val x = left + col * (cell + gap)
            val y = top + row * (cell + gap)
            Cell(x, y, x + cell, y + cell)
        }
    }
}

/**
 * Draws the recap card with the Android canvas, so the preview on screen and the exported PNG are the
 * same picture. Always night colours (docs/design/screens.md D30-03). It receives [RecapData], which has
 * counts and the calendar only: the letter cannot reach it.
 */
internal class RecapRenderer(
    context: Context,
    private val strings: Strings,
) {
    /** The few texts on the card, already translated. */
    data class Strings(
        val title: String,
        val range: String,
        val count: String,
        val caption: String,
    )

    private val serif: Typeface = ResourcesCompat.getFont(context, DesignR.font.young_serif_regular) ?: Typeface.SERIF
    private val sans: Typeface = ResourcesCompat.getFont(context, DesignR.font.manrope_bold) ?: Typeface.DEFAULT_BOLD

    fun draw(
        canvas: Canvas,
        data: RecapData,
        format: RecapFormat,
    ) {
        val w = format.width.toFloat()
        val h = format.height.toFloat()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        fill.color = Brand.Pine.toArgb()
        canvas.drawRect(0f, 0f, w, h, fill)
        hills(canvas, fill, w, h)

        val story = format == RecapFormat.STORY
        val titleY = if (story) 250f else 150f
        text(canvas, strings.title, w / 2f, titleY, 64f, sans, Brand.Mustard.toArgb())
        text(canvas, strings.range, w / 2f, titleY + 70f, 44f, sans, Brand.Cream.toArgb(), alpha = 200)

        val countY = if (story) 640f else 400f
        text(canvas, strings.count, w / 2f, countY, if (story) 200f else 170f, serif, Brand.Cream.toArgb())
        text(canvas, strings.caption, w / 2f, countY + 70f, 48f, sans, Brand.Cream.toArgb(), alpha = 220)

        val cell = if (story) 120f else 96f
        val gap = if (story) 20f else 16f
        val gridTop = if (story) 820f else 560f
        val rects = RecapLayout.cells(data.days.size, w, gridTop, cell, gap)
        val radius = cell * 0.22f
        data.days.forEachIndexed { i, state ->
            val r = rects[i].toRectF()
            when (state) {
                DayState.KEPT -> {
                    fill.style = Paint.Style.FILL
                    fill.color = Brand.Coral.toArgb()
                    canvas.drawRoundRect(r, radius, radius, fill)
                }
                DayState.MISSED -> outline(canvas, r, radius, Brand.Cream.toArgb(), 110)
                DayState.TODAY -> outline(canvas, r, radius, Brand.Mustard.toArgb(), 255)
                DayState.UPCOMING -> outline(canvas, r, radius, Brand.Cream.toArgb(), 50)
            }
        }
    }

    private fun outline(
        canvas: Canvas,
        r: RectF,
        radius: Float,
        color: Int,
        alpha: Int,
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = color
        p.alpha = alpha
        canvas.drawRoundRect(r, radius, radius, p)
    }

    private fun text(
        canvas: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        face: Typeface,
        color: Int,
        alpha: Int = 255,
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.typeface = face
        p.textSize = size
        p.color = color
        p.alpha = alpha
        p.textAlign = Paint.Align.CENTER
        canvas.drawText(value, x, y, p)
    }

    /** Two layers of cut-paper hills along the bottom edge. */
    private fun hills(
        canvas: Canvas,
        paint: Paint,
        w: Float,
        h: Float,
    ) {
        paint.style = Paint.Style.FILL
        val back = Path()
        back.moveTo(0f, h)
        back.lineTo(0f, h - 190f)
        back.cubicTo(w * 0.25f, h - 330f, w * 0.55f, h - 80f, w, h - 230f)
        back.lineTo(w, h)
        back.close()
        paint.color = 0xFF1F3F38.toInt()
        canvas.drawPath(back, paint)
        val front = Path()
        front.moveTo(0f, h)
        front.lineTo(0f, h - 90f)
        front.cubicTo(w * 0.3f, h - 20f, w * 0.65f, h - 190f, w, h - 70f)
        front.lineTo(w, h)
        front.close()
        paint.color = 0xFF2A5148.toInt()
        canvas.drawPath(front, paint)
    }

    companion object {
        fun strings(
            context: Context,
            data: RecapData,
            locale: Locale = Locale.getDefault(),
        ): Strings {
            val fmt = DateTimeFormatter.ofPattern("MMM d", locale)
            return Strings(
                title = context.getString(R.string.d30_03_card_title),
                range = context.getString(R.string.d30_03_card_range, data.start.format(fmt), data.end.format(fmt)),
                count = context.getString(R.string.d30_03_card_count, data.daysKept, data.lengthDays),
                caption = context.getString(R.string.d30_03_card_caption),
            )
        }

        fun render(
            context: Context,
            data: RecapData,
            format: RecapFormat,
        ): Bitmap {
            val bitmap = Bitmap.createBitmap(format.width, format.height, Bitmap.Config.ARGB_8888)
            RecapRenderer(context, strings(context, data)).draw(Canvas(bitmap), data, format)
            return bitmap
        }
    }
}
