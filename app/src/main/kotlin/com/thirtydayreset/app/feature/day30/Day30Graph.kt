package com.thirtydayreset.app.feature.day30

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Day 30: arrival and letter (one route with two steps), then the recap. */
fun NavGraphBuilder.day30Graph(navController: NavController) {
    composable(Routes.DAY30) {
        val context = LocalContext.current
        val viewModel: Day30ViewModel = viewModel(factory = Day30ViewModel.factory(context.applicationContext as ResetApp))
        val state by viewModel.state.collectAsStateWithLifecycle()
        when (val current = state) {
            Day30UiState.Loading -> Unit
            Day30UiState.Unavailable -> LaunchedEffect(Unit) { navController.popBackStack() }
            is Day30UiState.Content ->
                Day30Screen(
                    state = current,
                    onOpenLetter = viewModel::openLetter,
                    onLater = { navController.popBackStack() },
                    onSeeDays = { navController.navigate(Routes.DAY30_RECAP) },
                )
        }
    }
    composable(Routes.DAY30_RECAP) {
        val context = LocalContext.current
        val resources = LocalResources.current
        val viewModel: RecapViewModel = viewModel(factory = RecapViewModel.factory(context.applicationContext as ResetApp))
        val data by viewModel.data.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        data?.let { recap ->
            RecapScreen(
                data = recap,
                snackbarHostState = snackbar,
                canSave = RecapExporter.canSave,
                onShare = { format ->
                    scope.launch {
                        runCatching { withContext(Dispatchers.Default) { RecapExporter.shareIntent(context, recap, format) } }
                            .onSuccess { context.startActivity(it) }
                            .onFailure { snackbar.showSnackbar(resources.getString(R.string.d30_03_failed)) }
                    }
                },
                onSave = { format ->
                    scope.launch {
                        val saved =
                            runCatching {
                                withContext(
                                    Dispatchers.IO,
                                ) { RecapExporter.saveToPhotos(context, recap, format) }
                            }.getOrDefault(false)
                        snackbar.showSnackbar(resources.getString(if (saved) R.string.d30_03_saved else R.string.d30_03_failed))
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
