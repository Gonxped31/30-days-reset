package com.thirtydayreset.app.reminders

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

/**
 * Keeps the reminder time and switch in a private preferences file. It holds no personal data.
 * [com.thirtydayreset.app.AppGraph] schedules or cancels the work when these values change.
 */
class SharedPrefsReminderSettings(
    context: Context,
) : ReminderSettings {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val timeState = MutableStateFlow(readTime())
    private val enabledState = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))

    override val time: Flow<LocalTime> = timeState
    override val enabled: Flow<Boolean> = enabledState

    override suspend fun set(
        time: LocalTime,
        enabled: Boolean,
    ) {
        prefs
            .edit()
            .putString(KEY_TIME, time.toString())
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        timeState.value = time
        enabledState.value = enabled
    }

    private fun readTime(): LocalTime =
        prefs.getString(KEY_TIME, null)?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: ReminderSettings.DEFAULT_TIME

    internal companion object {
        const val FILE = "reminder_settings"
        private const val KEY_TIME = "time"
        private const val KEY_ENABLED = "enabled"
    }
}
