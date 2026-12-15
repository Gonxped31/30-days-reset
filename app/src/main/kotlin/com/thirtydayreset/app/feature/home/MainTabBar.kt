package com.thirtydayreset.app.feature.home

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode

/**
 * Bottom navigation: Today, Friends, Letters, Settings (design-system.md, "Other components").
 * Shared by the four main tabs. Whoever hosts a tab passes it [selected] and routes [onSelect].
 */
@Composable
fun MainTabBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        MainTab.entries.filter { it != MainTab.FRIENDS || BuildConfig.FRIENDS_ENABLED }.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(imageVector = tab.icon(), contentDescription = null) },
                label = { Text(stringResource(tab.label())) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

private fun MainTab.icon() =
    when (this) {
        MainTab.TODAY -> HomeIcons.Today
        MainTab.FRIENDS -> HomeIcons.People
        MainTab.LETTERS -> Glyphs.Mail
        MainTab.SETTINGS -> HomeIcons.Settings
    }

private fun MainTab.label() =
    when (this) {
        MainTab.TODAY -> R.string.nav_today
        MainTab.FRIENDS -> R.string.nav_friends
        MainTab.LETTERS -> R.string.nav_letters
        MainTab.SETTINGS -> R.string.nav_settings
    }

@Preview(name = "Tab bar, day")
@Composable
private fun MainTabBarDayPreview() {
    ResetTheme(themeMode = ThemeMode.Day) { MainTabBar(selected = MainTab.TODAY, onSelect = {}) }
}

@Preview(name = "Tab bar, night")
@Composable
private fun MainTabBarNightPreview() {
    ResetTheme(themeMode = ThemeMode.Night) { MainTabBar(selected = MainTab.LETTERS, onSelect = {}) }
}
