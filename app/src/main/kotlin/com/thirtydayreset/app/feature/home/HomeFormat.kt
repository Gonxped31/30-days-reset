package com.thirtydayreset.app.feature.home

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/** Date and time text in the device's locale and 12 or 24 hour setting (screens.md, conventions). */
internal object HomeFormat {
    /** "Thursday, December 10" */
    fun weekdayAndDate(
        date: LocalDate,
        locale: Locale,
    ): String = format(date, locale, "EEEEMMMMd")

    /** "Thursday" */
    fun weekday(
        date: LocalDate,
        locale: Locale,
    ): String = format(date, locale, "EEEE")

    /** "December 10" */
    fun monthAndDay(
        date: LocalDate,
        locale: Locale,
    ): String = format(date, locale, "MMMMd")

    /** "Dec 10" */
    fun shortDate(
        date: LocalDate,
        locale: Locale,
    ): String = format(date, locale, "MMMd")

    /** "December 10, 2026" */
    fun fullDate(
        date: LocalDate,
        locale: Locale,
    ): String = format(date, locale, "yMMMMd")

    private fun format(
        date: LocalDate,
        locale: Locale,
        skeleton: String,
    ): String = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(date)
}

@Composable
internal fun rememberLocale(): Locale = LocalConfiguration.current.locales[0]

/** Formats an epoch time as the device shows clock times, such as "9:41 PM" or "21:41". */
@Composable
internal fun rememberTimeText(epochMs: Long): String {
    val context = LocalContext.current
    return DateFormat.getTimeFormat(context).format(Date(epochMs))
}
