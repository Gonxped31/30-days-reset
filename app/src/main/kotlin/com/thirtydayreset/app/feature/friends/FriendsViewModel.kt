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
import com.thirtydayreset.core.remote.GroupMember
import com.thirtydayreset.core.remote.GroupRepository
import com.thirtydayreset.core.remote.Synced
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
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

    private val retries = MutableStateFlow(0)
    private var failed = false
    private val cached = MutableStateFlow(false)
    private var lastUpdate: Instant? = null

    private val pulse: Flow<Unit> = combine(ticks.onStart { emit(Unit) }, resumes) { _, _ -> }

    /** Null while loading. */
    private val loaded: Flow<Result<Loaded>?> =
        retries.flatMapLatest {
            load()
                .map<Loaded, Result<Loaded>?> { Result.success(it) }
                .onStart { if (failed) emit(null) }
                .catch { emit(Result.failure(it)) }
                .onEach {
                    failed = it?.isFailure == true
                    cached.value = it?.getOrNull()?.fromCache == true
                }
        }

    // Listeners answer from the cache first even when online, so only a lasting cache answer means offline.
    private val offline: Flow<Boolean> =
        cached.transformLatest {
            if (it) delay(OFFLINE_GRACE_MS)
            emit(it)
        }

    val state: StateFlow<FriendsUiState> =
        combine(loaded, offline, sheet, expiries) { result, isOffline, currentSheet, expiry ->
            val data = result?.getOrNull()
            val showOffline = isOffline && data?.fromCache == true
            when {
                result == null -> FriendsUiState.Loading
                data == null -> FriendsUiState.Error
                data.selected == null ->
                    when {
                        !data.fromCache -> FriendsUiState.Empty
                        // An empty cache does not prove there is no group.
                        showOffline -> FriendsUiState.Offline
                        else -> FriendsUiState.Loading
                    }
                else -> {
                    val group = data.selected
                    FriendsUiState.InGroups(
                        groups = data.groups.map { GroupChip(it.id, it.name) },
                        selected =
                            GroupDetail(
                                id = group.id,
                                name = group.name,
                                members = data.rows,
                                inviteCode = group.inviteCode,
                                inviteExpiresOn = expiry[group.inviteCode]?.let { dateOf(it) },
                            ),
                        canAddGroup = data.groups.size < GroupDetail.MAX_GROUPS,
                        sheet = currentSheet,
                        // No time when nothing of this group is on screen.
                        offline = if (showOffline) OfflineNotice(lastUpdate.takeIf { data.rows.isNotEmpty() }) else null,
                    )
                }
            }.also { current = it as? FriendsUiState.InGroups }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FriendsUiState.Loading)

    private class Loaded(
        val groups: List<Group>,
        val selected: Group?,
        val rows: List<MemberRow>,
        val fromCache: Boolean,
    )

    // Signs in once, before any listener starts.
    private fun load(): Flow<Loaded> =
        flow {
            myUid = groups.ensureSignedIn()
            emitAll(watch())
        }

    private fun watch(): Flow<Loaded> {
        val mine = groups.observeMyGroupsSynced().onEach { noteUpdate(it) }
        val selected =
            combine(mine, selectedId) { list, wanted -> list.value.firstOrNull { it.id == wanted } ?: list.value.firstOrNull() }
        val members =
            selected
                .map { it?.id }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    if (id == null) {
                        flowOf(id to Synced(emptyList<GroupMember>(), fromCache = false))
                    } else {
                        groups.observeMembersSynced(id).onEach { noteUpdate(it) }.map { id to it }
                    }
                }
        return combine(mine, selected, members, pulse) { list, group, (id, synced), _ ->
            // Right after a switch the members can still be the previous group's.
            if (id != group?.id) return@combine null
            val today = ProgramDay.dateOf(clock.instant(), clock.zone)
            val rows = memberRows(synced.value.map { it.uid to it.status }, myUid, today, clock.zone)
            Loaded(list.value, group, rows, list.fromCache || synced.fromCache)
        }.filterNotNull()
    }

    private fun noteUpdate(synced: Synced<*>) {
        if (!synced.fromCache) lastUpdate = clock.instant()
    }

    /** Call from ON_RESUME: refreshes my row in every group and the invite expiry. */
    fun onResume() {
        resumes.update { it + 1 }
        if (failed) retry()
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
            FriendsEvent.Retry -> retry()
        }
    }

    private fun retry() = retries.update { it + 1 }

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
        private const val OFFLINE_GRACE_MS = 3_000L

        fun factory(app: ResetApp): ViewModelProvider.Factory =
            vmFactory {
                val graph = app.graph
                FriendsViewModel(graph.groups, graph.myStatus, DeviceZoneClock())
            }
    }
}
