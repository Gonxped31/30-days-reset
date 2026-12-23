package com.thirtydayreset.app.reminders

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

/** What the person chose in Settings > Reminders (ST-05). */
interface ReminderSettings {
    /** Time of day for the daily check-in reminder. Defaults to [DEFAULT_TIME]. */
    val time: Flow<LocalTime>

    /** Whether the daily check-in reminder is on. On by default. */
    val enabled: Flow<Boolean>

    suspend fun set(
        time: LocalTime,
        enabled: Boolean,
    )

    /** Whether "One minute left" is posted before apps lock again. On by default. */
    val headsUp: Flow<Boolean>

    /** Whether friends' kind words are collected and announced. On by default. */
    val encouragement: Flow<Boolean>

    suspend fun setHeadsUp(enabled: Boolean)

    suspend fun setEncouragement(enabled: Boolean)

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
    private val headsUpState = MutableStateFlow(true)
    private val encouragementState = MutableStateFlow(true)
    override val headsUp: Flow<Boolean> = headsUpState
    override val encouragement: Flow<Boolean> = encouragementState

    override suspend fun setHeadsUp(enabled: Boolean) {
        headsUpState.value = enabled
    }

    override suspend fun setEncouragement(enabled: Boolean) {
        encouragementState.value = enabled
    }

    override suspend fun set(
        time: LocalTime,
        enabled: Boolean,
    ) {
        timeState.value = time
        enabledState.value = enabled
    }
}
