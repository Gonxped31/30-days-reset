package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.reminders.ReminderSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * ST-05. When [notificationsAllowed] is false the card explains it and the controls are disabled.
 * TODO(M2): "Someone joins your group" needs that notification to exist, and the quiet hours row
 * needs a decision: the daily reminder and day 30 can fall inside them.
 */
internal data class RemindersUiState(
    val enabled: Boolean = true,
    val time: LocalTime = ReminderSettings.DEFAULT_TIME,
    val notificationsAllowed: Boolean = true,
    val headsUp: Boolean = true,
    val encouragement: Boolean = true,
)

internal class RemindersViewModel(
    private val reminders: ReminderSettings,
) : ViewModel() {
    private val notificationsAllowed = MutableStateFlow(true)

    val state: StateFlow<RemindersUiState> =
        combine(
            reminders.enabled,
            reminders.time,
            notificationsAllowed,
            reminders.headsUp,
            reminders.encouragement,
            ::RemindersUiState,
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RemindersUiState())

    fun onEnabledChange(enabled: Boolean) {
        viewModelScope.launch { reminders.set(currentTime(), enabled) }
    }

    fun onTimeChange(time: LocalTime) {
        viewModelScope.launch { reminders.set(time, currentEnabled()) }
    }

    fun onHeadsUpChange(enabled: Boolean) {
        viewModelScope.launch { reminders.setHeadsUp(enabled) }
    }

    fun onEncouragementChange(enabled: Boolean) {
        viewModelScope.launch { reminders.setEncouragement(enabled) }
    }

    /** Call when the screen resumes, after the person may have changed the system setting. */
    fun onNotificationsChecked(allowed: Boolean) {
        notificationsAllowed.value = allowed
    }

    private suspend fun currentTime(): LocalTime = reminders.time.first()

    private suspend fun currentEnabled(): Boolean = reminders.enabled.first()
}
