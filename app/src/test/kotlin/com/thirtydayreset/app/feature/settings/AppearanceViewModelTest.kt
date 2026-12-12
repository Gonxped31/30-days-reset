package com.thirtydayreset.app.feature.settings

import com.thirtydayreset.app.appearance.FakeThemeSettings
import com.thirtydayreset.core.designsystem.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class AppearanceViewModelTest {
    private val settings = FakeThemeSettings()
    private val viewModel = AppearanceViewModel(settings)

    @Test
    fun `starts on match system`() {
        assertEquals(ThemeMode.System, viewModel.selected.value)
    }

    @Test
    fun `a choice is saved at once and shown as selected`() {
        ThemeMode.entries.forEach { mode ->
            viewModel.onSelect(mode)
            assertEquals(mode, settings.mode.value)
            assertEquals(mode, viewModel.selected.value)
        }
    }
}
