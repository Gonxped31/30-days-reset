package com.thirtydayreset.app.feature.settings

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.thirtydayreset.app.MainActivity
import com.thirtydayreset.app.billing.SharedPrefsEntitlementStore
import com.thirtydayreset.app.feature.friends.SharedPrefsInviteSlot
import com.thirtydayreset.app.reminders.SharedPrefsReminderSettings
import com.thirtydayreset.core.data.LocalDataWiper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Wipes everything stored on the device. Blocking disk work, called off the main thread. */
internal fun interface LocalWipe {
    fun wipeAll()
}

/** Removes this person's group data and anonymous account from the server. Throws if it could not. */
internal fun interface RemoteWipe {
    suspend fun wipeAll()
}

/** Starts the app again from a clean process so no stale database holder survives. */
internal fun interface AppRestart {
    fun restart()
}

internal class AndroidLocalWipe(
    private val context: Context,
) : LocalWipe {
    override fun wipeAll() {
        // Stop every timer and reminder first, so nothing fires for data that is gone.
        WorkManager
            .getInstance(context)
            .cancelAllWork()
            .result
            .get()
        NotificationManagerCompat.from(context).cancelAll() // the ongoing unlock notification included
        context.applicationContext.deleteSharedPreferences(SharedPrefsReminderSettings.FILE)
        context.applicationContext.deleteSharedPreferences(SharedPrefsEntitlementStore.FILE)
        context.applicationContext.deleteSharedPreferences(SharedPrefsInviteSlot.FILE)
        LocalDataWiper.wipeAll(context)
    }
}

internal class AndroidAppRestart(
    context: Context,
) : AppRestart {
    private val app = context.applicationContext

    override fun restart() {
        val launch =
            Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA_DATA_DELETED, true)
        app.startActivity(launch)
        Process.killProcess(Process.myPid())
    }
}

/** Boolean extra on the restart intent: the next launch may show "Your data has been deleted." */
const val EXTRA_DATA_DELETED = "data_deleted"

/**
 * ST-08. The server copy goes first: if that fails (offline), nothing is wiped, [Failed] is shown and
 * the person can try again, so a deleted phone never leaves group data behind. Then the local wipe.
 */
internal enum class DeletePhase { Confirm, Deleting, Failed }

internal data class DeleteDataUiState(
    val phase: DeletePhase = DeletePhase.Confirm,
    val exported: Boolean = false,
)

internal class DeleteDataViewModel(
    private val wipe: LocalWipe,
    private val restart: AppRestart,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val remote: RemoteWipe = RemoteWipe {},
) : ViewModel() {
    private val _state = MutableStateFlow(DeleteDataUiState())
    val state: StateFlow<DeleteDataUiState> = _state.asStateFlow()

    /** The checkbox is optional and never required. */
    fun onExportedChange(exported: Boolean) = _state.update { it.copy(exported = exported) }

    fun onDelete() {
        if (_state.value.phase == DeletePhase.Deleting) return
        _state.update { it.copy(phase = DeletePhase.Deleting) }
        viewModelScope.launch {
            try {
                remote.wipeAll()
                withContext(io) { wipe.wipeAll() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(phase = DeletePhase.Failed) }
                return@launch
            }
            restart.restart()
        }
    }
}
