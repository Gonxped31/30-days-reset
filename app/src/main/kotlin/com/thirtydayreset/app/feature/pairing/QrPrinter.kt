package com.thirtydayreset.app.feature.pairing

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.thirtydayreset.unlock.QrKey
import java.io.FileOutputStream
import java.io.IOException

/**
 * Prints the unlock code with the Android print framework, whose dialog also offers "Save as PDF".
 * The page holds the code and its caption only, black on white so any printer reads it. The secret
 * is rendered when the page is drawn and is not kept.
 */
internal object QrPrinter {
    /** Opens the print dialog. Returns false when this phone has no print service to ask. */
    fun print(
        context: Context,
        secret: QrSecret,
        jobName: String,
        caption: String,
    ): Boolean {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        manager.print(jobName, QrPrintAdapter(context, secret, jobName, caption), null)
        return true
    }
}

private class QrPrintAdapter(
    private val context: Context,
    private val secret: QrSecret,
    private val jobName: String,
    private val caption: String,
) : PrintDocumentAdapter() {
    private var document: PrintedPdfDocument? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        document = PrintedPdfDocument(context, newAttributes)
        if (cancellationSignal.isCanceled) {
            callback.onLayoutCancelled()
            return
        }
        val info =
            PrintDocumentInfo
                .Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
        callback.onLayoutFinished(info, newAttributes != oldAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        val pdf = document
        if (pdf == null) {
            callback.onWriteFailed(null)
            return
        }
        try {
            val page = pdf.startPage(0)
            draw(page.canvas, page.info.contentRect)
            pdf.finishPage(page)
            FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (_: IOException) {
            callback.onWriteFailed(null)
        } finally {
            pdf.close()
            document = null
        }
    }

    private fun draw(
        canvas: Canvas,
        area: Rect,
    ) {
        val side = (minOf(area.width(), area.height()) * CODE_SHARE).toInt()
        val code = QrKey.renderBitmap(secret.payload, CODE_PIXELS)
        val left = area.left + (area.width() - side) / 2
        val top = area.top + area.height() / 6
        val sharp = Paint().apply { isFilterBitmap = false } // keep the modules crisp
        canvas.drawBitmap(code, null, Rect(left, top, left + side, top + side), sharp)
        code.recycle()
        val text =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = CAPTION_SIZE_PT
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText(caption, area.exactCenterX(), (top + side + CAPTION_GAP_PT).toFloat(), text)
    }

    private companion object {
        const val CODE_SHARE = 0.7f
        const val CODE_PIXELS = 800
        const val CAPTION_SIZE_PT = 16f
        const val CAPTION_GAP_PT = 28
    }
}
