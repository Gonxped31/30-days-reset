package com.thirtydayreset.app.feature.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.vmFactory
import com.thirtydayreset.core.remote.GroupRepository
import com.thirtydayreset.core.remote.InviteCode
import com.thirtydayreset.core.remote.InvitePreview
import com.thirtydayreset.core.remote.JoinResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock

/** FR-02. [onCreated] gets the new group's id so the screen can open FR-03. */
data class CreateGroupUiState(
    val groupName: String = "",
    val myName: String = "",
    val creating: Boolean = false,
    val failed: Boolean = false,
) {
    val canCreate: Boolean get() = groupName.isNotBlank() && myName.isNotBlank() && !creating
}

class CreateGroupViewModel(
    private val groups: GroupRepository,
    private val myStatus: MyStatusSource,
) : ViewModel() {
    private val _state = MutableStateFlow(CreateGroupUiState())
    val state: StateFlow<CreateGroupUiState> = _state.asStateFlow()

    fun onGroupName(text: String) = _state.update { it.copy(groupName = text.take(GROUP_NAME_MAX), failed = false) }

    fun onMyName(text: String) = _state.update { it.copy(myName = text.take(DISPLAY_NAME_MAX), failed = false) }

    fun create(onCreated: (groupId: String) -> Unit) {
        val current = _state.value
        if (!current.canCreate) return
        _state.update { it.copy(creating = true, failed = false) }
        viewModelScope.launch {
            val myName = current.myName.trim()
            val result =
                runCatching {
                    groups.ensureSignedIn()
                    val status = checkNotNull(myStatus.statusFor(myName)) { "No reset to share yet" }
                    groups.createGroup(current.groupName.trim(), status)
                }
            result.onSuccess(onCreated)
            _state.update { it.copy(creating = false, failed = result.isFailure) }
        }
    }

    companion object {
        fun factory(app: ResetApp): ViewModelProvider.Factory = vmFactory { CreateGroupViewModel(app.graph.groups, app.graph.myStatus) }
    }
}

/** Why a code can't be used (FR-04 states). */
enum class JoinProblem { INVALID, EXPIRED, FULL, TOO_MANY_GROUPS, ALREADY_MEMBER, FAILED }

/** FR-04 (enter the code) and FR-05 (preview). */
data class JoinUiState(
    val code: String = "",
    val checking: Boolean = false,
    val problem: JoinProblem? = null,
    /** Set once the code checked out: the screen shows FR-05. */
    val preview: InvitePreview? = null,
    val myName: String = "",
    val joining: Boolean = false,
    /** The inviter's name when the link carried one; codes carry none. */
    val inviter: String? = null,
) {
    val canCheck: Boolean get() = code.length == InviteCode.LENGTH && !checking
    val canJoin: Boolean get() = preview != null && myName.isNotBlank() && !joining
}

class JoinViewModel(
    private val groups: GroupRepository,
    private val myStatus: MyStatusSource,
    private val clock: Clock,
    initialCode: String? = null,
    inviter: String? = null,
) : ViewModel() {
    private val _state =
        MutableStateFlow(JoinUiState(code = initialCode?.let(InviteCode::normalize).orEmpty(), inviter = inviter))
    val state: StateFlow<JoinUiState> = _state.asStateFlow()

    init {
        // A code that arrives with the screen (an invite link) goes straight to the preview, FR-05.
        if (_state.value.code.isNotEmpty()) check()
    }

    fun onCode(text: String) {
        val cleaned = text.uppercase().filter { it.isLetterOrDigit() }.take(InviteCode.LENGTH)
        _state.update { it.copy(code = cleaned, problem = null) }
    }

    fun onMyName(text: String) = _state.update { it.copy(myName = text.take(DISPLAY_NAME_MAX), problem = null) }

    /** FR-04 "Join": reads the invite and decides whether FR-05 can be shown. */
    fun check() {
        val code = InviteCode.normalize(_state.value.code)
        if (code == null) {
            _state.update { it.copy(problem = JoinProblem.INVALID) }
            return
        }
        if (!_state.value.canCheck) return
        _state.update { it.copy(checking = true, problem = null) }
        viewModelScope.launch {
            val outcome =
                runCatching {
                    groups.ensureSignedIn()
                    val preview = groups.lookupInvite(code)
                    val mine = groups.observeMyGroups().first()
                    when {
                        preview == null -> JoinProblem.INVALID to null
                        mine.any { it.id == preview.groupId } -> JoinProblem.ALREADY_MEMBER to null
                        preview.expiresAtEpochMs <= clock.millis() -> JoinProblem.EXPIRED to null
                        preview.memberCount >= GroupDetail.MAX_MEMBERS -> JoinProblem.FULL to null
                        mine.size >= GroupDetail.MAX_GROUPS -> JoinProblem.TOO_MANY_GROUPS to null
                        else -> null to preview
                    }
                }
            _state.update { s ->
                outcome.fold(
                    onSuccess = { (problem, preview) -> s.copy(checking = false, problem = problem, preview = preview) },
                    onFailure = { s.copy(checking = false, problem = JoinProblem.FAILED) },
                )
            }
        }
    }

    /** FR-05 "Join group". */
    fun join(onJoined: () -> Unit) {
        val s = _state.value
        if (!s.canJoin) return
        _state.update { it.copy(joining = true, problem = null) }
        viewModelScope.launch {
            val code = InviteCode.normalize(s.code)
            val result =
                runCatching {
                    val status = checkNotNull(myStatus.statusFor(s.myName.trim())) { "No reset to share yet" }
                    groups.joinGroup(checkNotNull(code), status)
                }
            val joined = result.getOrNull() is JoinResult.Joined
            if (joined) onJoined()
            _state.update {
                it.copy(
                    joining = false,
                    problem =
                        when (val r = result.getOrNull()) {
                            null -> JoinProblem.FAILED
                            is JoinResult.Joined -> null
                            JoinResult.NotFound -> JoinProblem.INVALID
                            JoinResult.Expired -> JoinProblem.EXPIRED
                            JoinResult.Full -> JoinProblem.FULL
                            JoinResult.TooManyGroups -> JoinProblem.TOO_MANY_GROUPS
                            JoinResult.AlreadyMember -> JoinProblem.ALREADY_MEMBER
                        },
                    preview = if (joined) it.preview else it.preview.takeIf { result.getOrNull() == null },
                )
            }
        }
    }

    /** From FR-05 back to FR-04. */
    fun backToCode() = _state.update { it.copy(preview = null, problem = null) }

    companion object {
        fun factory(
            app: ResetApp,
            initialCode: String?,
            inviter: String? = null,
        ): ViewModelProvider.Factory =
            vmFactory {
                val graph = app.graph
                JoinViewModel(graph.groups, graph.myStatus, java.time.Clock.systemUTC(), initialCode, inviter)
            }
    }
}
