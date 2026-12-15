package com.thirtydayreset.app.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.DeviceZoneClock
import com.thirtydayreset.app.feature.home.minuteTicks
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.remote.Group
import com.thirtydayreset.core.remote.GroupRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

/**
 * State and actions for FR-01, FR-06 and the FR-07/08/09 sheets. What a group sees of the person
 * comes only from [MyStatusSource]; nothing about letters, apps or notes is read here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModel(
    private val groups: GroupRepository,
    private val myStatus: MyStatusSource,
    private val clock: Clock,
    ticks: Flow<Unit> = minuteTicks(),
) : ViewModel() {
    private val selectedId = MutableStateFlow<String?>(null)
    private val sheet = MutableStateFlow<FriendsSheet>(FriendsSheet.None)
    private val resumes = MutableStateFlow(0)
    private val expiries = MutableStateFlow<Map<String, Long>>(emptyMap())
    private var myUid: String = ""
    private var current: FriendsUiState.InGroups? = null

    private val _effects = MutableSharedFlow<FriendsEffect>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val effects: SharedFlow<FriendsEffect> = _effects

    private val myGroups: Flow<List<Group>> =
        groups
            .observeMyGroups()
            .onStart { myUid = groups.ensureSignedIn() }

    private val pulse: Flow<Unit> = combine(ticks.onStart { emit(Unit) }, resumes) { _, _ -> }

    private val detail: Flow<Pair<Group, List<MemberRow>>?> =
        combine(myGroups, selectedId) { list, wanted -> list.firstOrNull { it.id == wanted } ?: list.firstOrNull() }
            .flatMapLatest { group ->
                if (group == null) {
                    flowOf(null)
                } else {
                    combine(groups.observeMembers(group.id), pulse) { members, _ ->
                        val today = ProgramDay.dateOf(clock.instant(), clock.zone)
                        group to memberRows(members.map { it.uid to it.status }, myUid, today, clock.zone)
                    }
                }
            }

    val state: StateFlow<FriendsUiState> =
        combine(myGroups, detail, sheet, expiries) { list, selected, currentSheet, expiry ->
            if (list.isEmpty() || selected == null) {
                FriendsUiState.Empty
            } else {
                val (group, rows) = selected
                FriendsUiState.InGroups(
                    groups = list.map { GroupChip(it.id, it.name) },
                    selected =
                        GroupDetail(
                            id = group.id,
                            name = group.name,
                            members = rows,
                            inviteCode = group.inviteCode,
                            inviteExpiresOn = expiry[group.inviteCode]?.let { dateOf(it) },
                        ),
                    canAddGroup = list.size < GroupDetail.MAX_GROUPS,
                    sheet = currentSheet,
                )
            }.also { current = it as? FriendsUiState.InGroups }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FriendsUiState.Loading)

    /** Call from ON_RESUME: refreshes my row in every group and the invite expiry. */
    fun onResume() {
        resumes.update { it + 1 }
        viewModelScope.launch { publishMyStatus() }
    }

    fun onEvent(event: FriendsEvent) {
        when (event) {
            is FriendsEvent.SelectGroup -> {
                selectedId.value = event.id
                viewModelScope.launch { publishMyStatus() }
            }
            FriendsEvent.OpenAddGroup -> sheet.value = FriendsSheet.AddGroup
            is FriendsEvent.OpenCheer -> openCheer(event.uid)
            is FriendsEvent.PickPreset ->
                sheet.update {
                    if (it is FriendsSheet.Cheer &&
                        !it.sentToday
                    ) {
                        it.copy(selectedPreset = event.presetId)
                    } else {
                        it
                    }
                }
            FriendsEvent.SendCheer -> sendCheer()
            FriendsEvent.GetNewCode -> getNewCode()
            FriendsEvent.OpenRename -> sheet.value = FriendsSheet.Rename(current?.selected?.name.orEmpty())
            is FriendsEvent.RenameText ->
                sheet.update {
                    if (it is FriendsSheet.Rename) {
                        it.copy(
                            draft = event.text.take(GROUP_NAME_MAX),
                        )
                    } else {
                        it
                    }
                }
            FriendsEvent.SaveRename -> saveRename()
            FriendsEvent.AskLeave -> sheet.value = FriendsSheet.ConfirmLeave
            FriendsEvent.ConfirmLeave -> leave()
            FriendsEvent.CloseSheet -> sheet.value = FriendsSheet.None
        }
    }

    private fun openCheer(uid: String) {
        val row = current?.selected?.members?.firstOrNull { it.uid == uid && !it.isMe } ?: return
        sheet.value = FriendsSheet.Cheer(toUid = uid, toName = row.name)
    }

    private fun sendCheer() {
        val open = sheet.value as? FriendsSheet.Cheer ?: return
        val preset = open.selectedPreset ?: return
        val groupId = current?.selected?.id ?: return
        if (open.sending || open.sentToday) return
        sheet.value = open.copy(sending = true, failed = false)
        viewModelScope.launch {
            val result = runCatching { groups.sendCheer(groupId, open.toUid, preset) }
            sheet.update { now ->
                if (now !is FriendsSheet.Cheer || now.toUid != open.toUid) {
                    now
                } else {
                    result.fold(
                        onSuccess = { sent ->
                            now
                                .copy(
                                    sending = false,
                                    sentToday = true,
                                    failed = false,
                                ).also { if (sent) _effects.tryEmit(FriendsEffect.CheerSent(open.toName)) }
                        },
                        onFailure = { now.copy(sending = false, failed = true) },
                    )
                }
            }
            if (result.getOrNull() == true) sheet.value = FriendsSheet.None
        }
    }

    private fun getNewCode() {
        val groupId = current?.selected?.id ?: return
        viewModelScope.launch {
            if (runCatching { groups.newInviteCode(groupId) }.isSuccess) {
                readExpiry()
                _effects.tryEmit(FriendsEffect.NewCodeReady)
            }
        }
    }

    private fun saveRename() {
        val open = sheet.value as? FriendsSheet.Rename ?: return
        val groupId = current?.selected?.id ?: return
        val name = open.draft.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            runCatching { groups.renameGroup(groupId, name) }
            sheet.value = FriendsSheet.None
        }
    }

    private fun leave() {
        val groupId = current?.selected?.id ?: return
        viewModelScope.launch {
            runCatching { groups.leaveGroup(groupId) }
            selectedId.value = null
            sheet.value = FriendsSheet.None
        }
    }

    /** Refreshes my row in the group on screen. The name is the one I chose for that group. */
    private suspend fun publishMyStatus() {
        val open = current?.selected ?: return
        val name = open.members.firstOrNull { it.isMe }?.name ?: return
        val status = myStatus.statusFor(name) ?: return
        runCatching { groups.updateMyStatus(open.id, status) }
        readExpiry()
    }

    private suspend fun readExpiry() {
        val code = current?.selected?.inviteCode ?: return
        val preview = runCatching { groups.lookupInvite(code) }.getOrNull() ?: return
        expiries.update { it + (code to preview.expiresAtEpochMs) }
    }

    private fun dateOf(epochMs: Long) = ProgramDay.dateOf(Instant.ofEpochMilli(epochMs), clock.zone)

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val graph = app.graph
                FriendsViewModel(graph.groups, graph.myStatus, DeviceZoneClock())
            }
    }
}
