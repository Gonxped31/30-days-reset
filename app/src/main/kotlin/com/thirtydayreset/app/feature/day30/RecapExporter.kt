package com.thirtydayreset.app.feature.day30

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.R
import java.io.File

/** Turns the recap card into a PNG and hands it to the share sheet or the photo library. Runs off the main thread. */
internal object RecapExporter {
    private const val DIR = "recap"

    /** Writes the PNG to the app's cache and returns a content URI for the share sheet. Overwrites the previous one. */
    fun shareIntent(
        context: Context,
        data: RecapData,
        format: RecapFormat,
    ): Intent {
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        val file = File(dir, "recap-${format.name.lowercase()}.png")
        val bitmap = RecapRenderer.render(context, data, format)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", file)
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent
            .createChooser(send, context.getString(R.string.d30_03_share_chooser))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Saving to the photo library needs no permission from Android 10; older phones can still share. */
    val canSave: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Saves to Pictures/30-Day Reset. Returns false if it could not. */
    fun saveToPhotos(
        context: Context,
        data: RecapData,
        format: RecapFormat,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "30-day-reset-recap-${format.name.lowercase()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/30-Day Reset")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val bitmap = RecapRenderer.render(context, data, format)
        val ok =
            try {
                resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
            } finally {
                bitmap.recycle()
            }
        if (!ok) {
            resolver.delete(uri, null, null)
            return false
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return true
    }
}
