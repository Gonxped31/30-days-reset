package com.thirtydayreset.app.reminders

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

/**
 * Keeps the reminder time and switches in a private preferences file. It holds no personal data.
 * [com.thirtydayreset.app.AppGraph] schedules or cancels the work when these values change.
 */
class SharedPrefsReminderSettings internal constructor(
    private val prefs: SharedPreferences,
) : ReminderSettings {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE))

    private val timeState = MutableStateFlow(readTime())
    private val enabledState = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))

    override val time: Flow<LocalTime> = timeState
    override val enabled: Flow<Boolean> = enabledState
    private val headsUpState = MutableStateFlow(prefs.getBoolean(KEY_HEADS_UP, true))
    private val encouragementState = MutableStateFlow(prefs.getBoolean(KEY_ENCOURAGEMENT, true))
    override val headsUp: Flow<Boolean> = headsUpState
    override val encouragement: Flow<Boolean> = encouragementState

    override suspend fun setHeadsUp(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HEADS_UP, enabled).apply()
        headsUpState.value = enabled
    }

    override suspend fun setEncouragement(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENCOURAGEMENT, enabled).apply()
        encouragementState.value = enabled
    }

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
        private const val KEY_HEADS_UP = "heads_up"
        private const val KEY_ENCOURAGEMENT = "encouragement"
    }
}
