package com.thirtydayreset.app.appearance

import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The theme the person chose in Settings > Theme (ST-10). It applies to every screen, including the block screen. */
interface ThemeSettings {
    /** Always holds a value, so the very first frame already uses the saved choice. */
    val mode: StateFlow<ThemeMode>

    fun set(mode: ThemeMode)
}

/** In-memory [ThemeSettings] for tests and previews. */
class FakeThemeSettings(
    initial: ThemeMode = ThemeMode.System,
) : ThemeSettings {
    override val mode = MutableStateFlow(initial)

    override fun set(mode: ThemeMode) {
        this.mode.value = mode
    }
}
