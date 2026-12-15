package com.thirtydayreset.app.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.remote.GroupRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** FR-03: the code of one group, with its expiry date. */
data class InviteUiState(
    val groupName: String,
    val code: String,
    val expiresOn: LocalDate?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class InviteViewModel(
    private val groups: GroupRepository,
    private val groupId: String,
    private val clock: Clock,
) : ViewModel() {
    private val expiries = MutableStateFlow<Map<String, Long>>(emptyMap())

    val state: StateFlow<InviteUiState?> =
        combine(groups.observeMyGroups().map { list -> list.firstOrNull { it.id == groupId } }, expiries) { group, expiry ->
            group?.let { InviteUiState(it.name, it.inviteCode, expiry[it.inviteCode]?.let(::dateOf)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        viewModelScope.launch { readExpiry() }
    }

    fun newCode() {
        viewModelScope.launch {
            runCatching { groups.newInviteCode(groupId) }
            readExpiry()
        }
    }

    private suspend fun readExpiry() {
        val group = groups.observeMyGroups().first().firstOrNull { it.id == groupId } ?: return
        val preview = runCatching { groups.lookupInvite(group.inviteCode) }.getOrNull() ?: return
        expiries.update { it + (group.inviteCode to preview.expiresAtEpochMs) }
    }

    private fun dateOf(epochMs: Long) = ProgramDay.dateOf(Instant.ofEpochMilli(epochMs), clock.zone)

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(
            app: ResetApp,
            groupId: String,
        ): ViewModelProvider.Factory = vmFactory { InviteViewModel(app.graph.groups, groupId, DeviceZoneClock()) }
    }
}
