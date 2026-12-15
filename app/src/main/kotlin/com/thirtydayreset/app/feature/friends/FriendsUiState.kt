package com.thirtydayreset.app.feature.friends

import java.time.LocalDate

/** FR-01 and FR-06: the Friends tab. The group switcher and sheets live in the state. */
sealed interface FriendsUiState {
    data object Loading : FriendsUiState

    /** FR-01. */
    data object Empty : FriendsUiState

    data class InGroups(
        val groups: List<GroupChip>,
        val selected: GroupDetail,
        val canAddGroup: Boolean,
        val sheet: FriendsSheet = FriendsSheet.None,
    ) : FriendsUiState
}

data class GroupChip(
    val id: String,
    val name: String,
)

data class GroupDetail(
    val id: String,
    val name: String,
    val members: List<MemberRow>,
    val inviteCode: String,
    /** Null until the invite has been read. */
    val inviteExpiresOn: LocalDate?,
) {
    val isFull: Boolean get() = members.size >= MAX_MEMBERS
    val isSolo: Boolean get() = members.size <= 1

    companion object {
        const val MAX_MEMBERS = 5
        const val MAX_GROUPS = 3
    }
}

sealed interface FriendsSheet {
    data object None : FriendsSheet

    /** FR-09. */
    data object AddGroup : FriendsSheet

    /** FR-08. */
    data object ConfirmLeave : FriendsSheet

    data class Rename(
        val draft: String,
    ) : FriendsSheet

    /** FR-07. [sentToday] disables Send. */
    data class Cheer(
        val toUid: String,
        val toName: String,
        val selectedPreset: Int? = null,
        val sentToday: Boolean = false,
        val sending: Boolean = false,
        val failed: Boolean = false,
    ) : FriendsSheet
}

/** One-time messages for the snackbar. */
sealed interface FriendsEffect {
    data object NewCodeReady : FriendsEffect

    data class CheerSent(
        val toName: String,
    ) : FriendsEffect
}

sealed interface FriendsEvent {
    data class SelectGroup(
        val id: String,
    ) : FriendsEvent

    data object OpenAddGroup : FriendsEvent

    data class OpenCheer(
        val uid: String,
    ) : FriendsEvent

    data class PickPreset(
        val presetId: Int,
    ) : FriendsEvent

    data object SendCheer : FriendsEvent

    data object GetNewCode : FriendsEvent

    data object OpenRename : FriendsEvent

    data class RenameText(
        val text: String,
    ) : FriendsEvent

    data object SaveRename : FriendsEvent

    data object AskLeave : FriendsEvent

    data object ConfirmLeave : FriendsEvent

    data object CloseSheet : FriendsEvent
}

const val GROUP_NAME_MAX = 30
const val DISPLAY_NAME_MAX = 20
