package com.thirtydayreset.app.feature.letters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.MainTab

@Composable
fun LettersRoute(
    onOpenTab: (MainTab) -> Unit,
    onTurnBlockingBackOn: () -> Unit,
    onOpenLetter: (Long) -> Unit,
    viewModel: LettersViewModel = viewModel(factory = LettersViewModel.factory(LocalContext.current.applicationContext as ResetApp)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    LettersScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is LettersEvent.OpenTab -> onOpenTab(event.tab)
                LettersEvent.TurnBlockingBackOn -> onTurnBlockingBackOn()
                is LettersEvent.OpenLetter -> onOpenLetter(event.id)
                else -> viewModel.onEvent(event)
            }
        },
    )
}
