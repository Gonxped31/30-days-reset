package com.thirtydayreset.app.feature.settings

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.blocking.api.BlockDecider
import com.thirtydayreset.core.data.BlockedAppRepository
import com.thirtydayreset.core.data.KeyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class InstalledApp(
    val packageName: String,
    val label: String,
)

/** The apps the person could block: launchable, not always-allowed, not this app. */
internal fun interface InstalledApps {
    suspend fun launchable(): List<InstalledApp>
}

internal class PackageManagerInstalledApps(
    context: Context,
) : InstalledApps {
    private val app = context.applicationContext

    override suspend fun launchable(): List<InstalledApp> =
        withContext(Dispatchers.IO) {
            val pm = app.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm
                .queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { (pkg, _) -> pkg != app.packageName && pkg !in BlockDecider.alwaysAllowed }
                .distinctBy { it.first }
                .map { (pkg, label) -> InstalledApp(pkg, label) }
        }
}

/** ST-03. [gateApp] names the app a sticker tap would remove while [gate] is set. */
internal data class BlockedAppsUiState(
    val loading: Boolean = true,
    val blocked: List<InstalledApp> = emptyList(),
    val notBlocked: List<InstalledApp> = emptyList(),
    val gate: GatePrompt? = null,
    val gateApp: String? = null,
    /** False while blocking is off: there is nothing to unlock. */
    val showEmergency: Boolean = true,
)

internal class BlockedAppsViewModel(
    private val blockedApps: BlockedAppRepository,
    keys: KeyRepository,
    private val installed: InstalledApps,
    blockingRuns: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {
    private val gate = KeyGate<InstalledApp>(keys)
    private val gateApp = MutableStateFlow<String?>(null)
    private val installedList = MutableStateFlow<List<InstalledApp>?>(null)

    init {
        viewModelScope.launch { installedList.value = installed.launchable() }
    }

    val state: StateFlow<BlockedAppsUiState> =
        combine(blockedApps.observeApps(), installedList, gate.prompt, gateApp, blockingRuns) { blocked, list, prompt, gateLabel, runs ->
            val blockedPackages = blocked.mapTo(HashSet()) { it.packageName }
            BlockedAppsUiState(
                loading = list == null,
                blocked = blocked.map { InstalledApp(it.packageName, it.label) }.sortedBy { it.label.lowercase() },
                notBlocked = list.orEmpty().filter { it.packageName !in blockedPackages }.sortedBy { it.label.lowercase() },
                gate = prompt,
                gateApp = gateLabel.takeIf { prompt != null },
                showEmergency = runs,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BlockedAppsUiState(showEmergency = blockingRuns.value))

    /** Adding is instant. */
    fun onAdd(app: InstalledApp) {
        viewModelScope.launch { blockedApps.add(app.packageName, app.label) }
    }

    /** Removing needs the key (or the 24-hour path, offered by the sheet). */
    fun onRemove(app: InstalledApp) {
        viewModelScope.launch {
            gateApp.value = app.label
            if (gate.request(app)) blockedApps.remove(app.packageName)
        }
    }

    fun onKeyRead(fingerprintHex: String?) {
        viewModelScope.launch { gate.onRead(fingerprintHex)?.let { blockedApps.remove(it.packageName) } }
    }

    fun onGateCancel() = gate.cancel()
}
