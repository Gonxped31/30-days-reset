package com.thirtydayreset.app.feature.permissions

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/**
 * PERM-01. Holds only whether the "Not now" sheet is open. Consent is never inferred: the only way
 * to the system settings is the "Agree and continue" button, which the screen reports as a click.
 * Leaving by Back, by swiping the sheet away or by tapping outside it is not consent.
 *
 * [isServiceOn] says whether the Accessibility service is already on; then the screen is skipped.
 */
class DisclosureViewModel(
    isServiceOn: () -> Boolean,
) : ViewModel() {
    val serviceAlreadyOn: Boolean = isServiceOn()

    private val _state = MutableStateFlow(DisclosureUiState())
    val state: StateFlow<DisclosureUiState> = _state.asStateFlow()

    fun onNotNow() = _state.update { it.copy(notNowSheetVisible = true) }

    fun onSheetDismissed() = _state.update { it.copy(notNowSheetVisible = false) }
}

data class DisclosureUiState(
    val notNowSheetVisible: Boolean = false,
)

enum class HandoffStage {
    /** Showing the three steps. */
    Steps,

    /** Back from Settings with the service on. */
    Enabled,

    /** Back from Settings, service still off. */
    NotEnabled,
}

data class HandoffUiState(
    val stage: HandoffStage = HandoffStage.Steps,
)

/**
 * PERM-02. After the person opens the system settings ([onSettingsOpened]) the screen asks again
 * each time it resumes ([onResumed]). When the service is on it shows "Blocking is on" and moves
 * on by itself after [autoContinueMillis].
 */
class SettingsHandoffViewModel(
    private val isServiceOn: () -> Boolean,
    private val autoContinueMillis: Long = AUTO_CONTINUE_MILLIS,
) : ViewModel() {
    private val _state = MutableStateFlow(HandoffUiState())
    val state: StateFlow<HandoffUiState> = _state.asStateFlow()

    private val _done = Channel<Unit>(Channel.CONFLATED)

    /** Emits once, when it is time to leave the screen. */
    val done: Flow<Unit> = _done.receiveAsFlow()

    private var settingsOpened = false
    private var finished = false

    fun onSettingsOpened() {
        settingsOpened = true
    }

    /** Called every time the screen resumes. Cancelled with the screen, so the delay restarts on the next resume. */
    suspend fun onResumed() {
        when {
            isServiceOn() -> {
                _state.value = HandoffUiState(HandoffStage.Enabled)
                delay(autoContinueMillis)
                finish()
            }
            settingsOpened -> _state.value = HandoffUiState(HandoffStage.NotEnabled)
            else -> _state.value = HandoffUiState(HandoffStage.Steps)
        }
    }

    fun onContinue() {
        if (_state.value.stage == HandoffStage.Enabled) finish()
    }

    private fun finish() {
        if (finished) return
        finished = true
        _done.trySend(Unit)
    }

    companion object {
        const val AUTO_CONTINUE_MILLIS = 1_500L
    }
}

/** PERM-03: whether the system prompt is needed at all. */
object NotificationsStep {
    private const val FIRST_RUNTIME_PERMISSION_SDK = 33

    /** Android 12 and older grant notifications at install, so the screen is skipped. */
    fun shouldAsk(
        sdkInt: Int,
        alreadyGranted: Boolean,
    ): Boolean = sdkInt >= FIRST_RUNTIME_PERMISSION_SDK && !alreadyGranted
}
