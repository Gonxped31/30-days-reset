package com.thirtydayreset.app.feature.onboarding.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.BlockedAppRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class AppRow(
    val packageName: String,
    val label: String,
    val picked: Boolean,
)

/** ON-03. */
internal data class PickAppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    /** "Suggested" section; empty while searching or when none of the known apps is installed. */
    val suggested: List<AppRow> = emptyList(),
    /** "All apps" section; empty while searching. */
    val all: List<AppRow> = emptyList(),
    /** Matches while [searching]. */
    val results: List<AppRow> = emptyList(),
    val pickedCount: Int = 0,
) {
    val searching: Boolean get() = query.isNotBlank()
    val canContinue: Boolean get() = pickedCount > 0

    /** Past this many picks the screen adds a gentle note. */
    val showManyNote: Boolean get() = pickedCount >= MANY_APPS

    companion object {
        const val MANY_APPS = 8
    }
}

internal class PickAppsViewModel(
    private val source: LaunchableAppSource,
    private val blockedApps: BlockedAppRepository,
) : ViewModel() {
    private val catalog = MutableStateFlow<AppCatalog?>(null)
    private val query = MutableStateFlow("")
    private val picked = blockedApps.observePackages().stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val state: StateFlow<PickAppsUiState> =
        combine(catalog, picked, query) { loaded, pickedPackages, text ->
            if (loaded == null) {
                PickAppsUiState(loading = true, query = text, pickedCount = pickedPackages.size)
            } else {
                val searching = text.isNotBlank()

                fun row(app: LaunchableApp) = AppRow(app.packageName, app.label, app.packageName in pickedPackages)
                PickAppsUiState(
                    loading = false,
                    query = text,
                    suggested = if (searching) emptyList() else loaded.suggested.map(::row),
                    all = if (searching) emptyList() else loaded.all.map(::row),
                    results = if (searching) loaded.search(text).map(::row) else emptyList(),
                    // Count only apps that can still be listed, so the number matches what is on screen.
                    pickedCount = loaded.everything.count { it.packageName in pickedPackages },
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PickAppsUiState())

    init {
        viewModelScope.launch {
            catalog.value =
                try {
                    source.load()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppCatalog(emptyList(), emptyList())
                }
        }
    }

    fun onQueryChange(text: String) {
        query.value = text
    }

    fun onToggle(packageName: String) {
        val app = catalog.value?.everything?.firstOrNull { it.packageName == packageName } ?: return
        val alreadyPicked = packageName in picked.value
        viewModelScope.launch {
            if (alreadyPicked) blockedApps.remove(packageName) else blockedApps.add(packageName, app.label)
        }
    }

    suspend fun icon(packageName: String) = source.icon(packageName)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
