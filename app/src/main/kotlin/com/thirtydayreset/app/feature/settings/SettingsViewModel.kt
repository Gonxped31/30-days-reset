package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.appearance.ThemeSettings
import com.thirtydayreset.app.reminders.ReminderSettings
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.KeyRepository
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.data.UnlockWindow
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalTime

/** What the sticker row says. */
internal sealed interface StickerSummary {
    data object NotPaired : StickerSummary

    data class Paired(
        val location: String?,
    ) : StickerSummary
}

/** ST-01. The list is always shown; values fill in as the database answers. */
internal data class SettingsUiState(
    val unlockMinutes: Int = UnlockWindow.DEFAULT_MINUTES,
    val blockedAppCount: Int = 0,
    val sticker: StickerSummary = StickerSummary.NotPaired,
    val remindersEnabled: Boolean = true,
    val reminderTime: LocalTime = ReminderSettings.DEFAULT_TIME,
    /** Set while the 24-hour "End my reset" wait runs. */
    val endWait: WaitRemaining? = null,
    /** Hidden once the reset has ended or completed. */
    val showEndReset: Boolean = true,
    val accessibilityOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
    val versionName: String = "",
)

internal class SettingsViewModel(
    reset: ResetRepository,
    blockedApps: BlockedAppRepository,
    keys: KeyRepository,
    reminders: ReminderSettings,
    theme: ThemeSettings,
    clock: SettingsClock,
    ticker: Flow<Unit>,
    private val versionName: String,
    private val isBlockingPermissionOn: () -> Boolean,
) : ViewModel() {
    private val accessibilityOn = MutableStateFlow(isBlockingPermissionOn())

    private val reminderValues = combine(reminders.time, reminders.enabled) { time, enabled -> time to enabled }
    private val endWait: Flow<WaitRemaining?> =
        combine(reset.observeEndRequest(), ticker) { request, _ -> request?.remaining(clock) }

    private val summary: Flow<SettingsUiState> =
        combine(
            reset.observePlan(),
            blockedApps.observePackages().map { it.size },
            keys.observeKey(),
            reminderValues,
            endWait,
        ) { plan, count, key, reminder, wait ->
            SettingsUiState(
                unlockMinutes = plan?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES,
                blockedAppCount = count,
                sticker = key?.let { StickerSummary.Paired(it.locationLabel) } ?: StickerSummary.NotPaired,
                remindersEnabled = reminder.second,
                reminderTime = reminder.first,
                endWait = wait,
                showEndReset = plan?.status != ResetStatus.ENDED && plan?.status != ResetStatus.COMPLETED,
                versionName = versionName,
            )
        }

    val state: StateFlow<SettingsUiState> =
        combine(summary, accessibilityOn, theme.mode) { base, on, mode -> base.copy(accessibilityOn = on, themeMode = mode) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(versionName = versionName))

    /** Call when the screen resumes: the person may have changed the permission in system settings. */
    fun onResumed() {
        accessibilityOn.value = isBlockingPermissionOn()
    }
}
