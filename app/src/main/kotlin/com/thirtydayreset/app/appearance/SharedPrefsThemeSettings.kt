package com.thirtydayreset.app.appearance

import android.content.Context
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps the theme choice in a private preferences file. It holds no personal data. */
class SharedPrefsThemeSettings(
    context: Context,
) : ThemeSettings {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    override val mode: StateFlow<ThemeMode> = state.asStateFlow()

    override fun set(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        state.value = mode
    }

    private fun read(): ThemeMode {
        val saved = prefs.getString(KEY_MODE, null)
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.System
    }

    private companion object {
        const val FILE = "theme_settings"
        const val KEY_MODE = "mode"
    }
}
