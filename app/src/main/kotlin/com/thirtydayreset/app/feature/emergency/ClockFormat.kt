package com.thirtydayreset.app.feature.emergency

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Date

/** A time of day in the device's 12 or 24-hour setting (screens.md: "Times use the device's 12/24-hour setting"). */
@Composable
internal fun rememberClockTime(epochMs: Long): String {
    val context = LocalContext.current
    return remember(epochMs, context) { DateFormat.getTimeFormat(context).format(Date(epochMs)) }
}
