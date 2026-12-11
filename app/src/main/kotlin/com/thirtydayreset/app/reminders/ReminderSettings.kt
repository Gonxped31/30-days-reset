package com.thirtydayreset.app.reminders

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

/**
 * The daily check-in reminder the person chose in Settings > Reminders (ST-05). The real
 * implementation stores the choice, schedules the notification and owns the notification channel.
 */
interface ReminderSettings {
    /** Time of day for the daily check-in reminder. Defaults to [DEFAULT_TIME]. */
    val time: Flow<LocalTime>

    /** Whether the daily check-in reminder is on. On by default. */
    val enabled: Flow<Boolean>

    suspend fun set(
        time: LocalTime,
        enabled: Boolean,
    )

    companion object {
        val DEFAULT_TIME: LocalTime = LocalTime.of(20, 0)
    }
}

/** In-memory [ReminderSettings] for tests and previews. Nothing is scheduled. */
class FakeReminderSettings(
    time: LocalTime = ReminderSettings.DEFAULT_TIME,
    enabled: Boolean = true,
) : ReminderSettings {
    private val timeState = MutableStateFlow(time)
    private val enabledState = MutableStateFlow(enabled)

    override val time: Flow<LocalTime> = timeState
    override val enabled: Flow<Boolean> = enabledState

    override suspend fun set(
        time: LocalTime,
        enabled: Boolean,
    ) {
        timeState.value = time
        enabledState.value = enabled
    }
}
