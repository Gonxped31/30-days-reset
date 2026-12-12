package com.thirtydayreset.app.feature.settings

import androidx.lifecycle.ViewModel
import com.thirtydayreset.app.appearance.ThemeSettings
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.StateFlow

/** ST-10. The choice is saved at once and every screen follows it. */
internal class AppearanceViewModel(
    private val settings: ThemeSettings,
) : ViewModel() {
    val selected: StateFlow<ThemeMode> = settings.mode

    fun onSelect(mode: ThemeMode) = settings.set(mode)
}
