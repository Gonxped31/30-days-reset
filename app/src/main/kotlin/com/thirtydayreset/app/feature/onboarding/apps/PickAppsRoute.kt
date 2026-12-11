package com.thirtydayreset.app.feature.onboarding.apps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.thirtydayreset.app.ResetApp

/** ON-03 wired to its ViewModel. */
@Composable
internal fun PickAppsRoute(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = LocalContext.current.applicationContext as ResetApp
    val viewModel: PickAppsViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer { PickAppsViewModel(PackageManagerAppSource(app), app.graph.data.blockedApps) }
                },
        )
    val state by viewModel.state.collectAsStateWithLifecycle()
    PickAppsScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onToggle = viewModel::onToggle,
        onContinue = onContinue,
        onBack = onBack,
        iconLoader = viewModel::icon,
        modifier = modifier,
    )
}
