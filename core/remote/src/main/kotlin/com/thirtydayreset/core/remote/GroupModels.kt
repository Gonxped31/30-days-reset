package com.thirtydayreset.core.remote

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Wire values of `members/{uid}.status`. "Missed yesterday" is derived from lastCheckIn, not stored. */
enum class MemberState(
    val wire: String,
) {
    ACTIVE("active"),
    PAUSED("paused"), // letters-only mode or blocking turned off
    DONE("done"),
}

/**
 * The complete list of what one user shares with their group. Adding a field here means:
 * update firebase/firestore.rules (keys().hasOnly), its tests, docs/data-model.md,
 * docs/privacy.md and the Data safety answers. See CONTRIBUTING.md, "Changing Firestore rules".
 */
data class MemberStatus(
    /** 1-20 characters, chosen per group. */
    val displayName: String,
    /** ISO-8601 local date the reset started, e.g. "2027-01-02". */
    val startDate: String,
    val currentDay: Int,
    /** Days kept, 0..currentDay. The main number; there is no streak counter. */
    val daysKept: Int,
    /** Server timestamp of the last check-in, as epoch millis; null before the first. */
    val lastCheckInEpochMs: Long?,
    val state: MemberState,
)

data class Group(
    /** Random Firestore id, never shown to people. */
    val id: String,
    /** 1-30 characters. */
    val name: String,
    /** The current invite code. Older codes stop working when a new one is made. */
    val inviteCode: String,
    val memberIds: List<String>,
)

data class GroupMember(
    val uid: String,
    val status: MemberStatus,
)

/** What someone with a code sees before joining: the group name and how many people are in it. */
data class InvitePreview(
    val groupId: String,
    val groupName: String,
    val memberCount: Int,
    val expiresAtEpochMs: Long,
)

/** A preset kind word, as an index into the fixed list in strings.xml. Never free text. */
data class Cheer(
    val fromUid: String,
    val presetId: Int,
    val sentAtEpochMs: Long,
)

/** A listener value. [fromCache] means the server has not confirmed it, so it may be old or incomplete. */
data class Synced<T>(
    val value: T,
    val fromCache: Boolean,
)

interface GroupRepository {
    /** True once this phone has a group account. Background work checks this first so it never creates an account by itself. */
    fun isSignedIn(): Boolean

    /** Silent anonymous sign-in; returns the uid. Idempotent. */
    suspend fun ensureSignedIn(): String

    fun observeMyGroups(): Flow<List<Group>>

    fun observeMembers(groupId: String): Flow<List<GroupMember>>

    /** Like [observeMyGroups], but says where each value came from and fails with the listener's error. */
    fun observeMyGroupsSynced(): Flow<Synced<List<Group>>> = observeMyGroups().map { Synced(it, fromCache = false) }

    /** Like [observeMembers], with the same additions as [observeMyGroupsSynced]. */
    fun observeMembersSynced(groupId: String): Flow<Synced<List<GroupMember>>> =
        observeMembers(groupId).map { Synced(it, fromCache = false) }

    /** Reads `invites/{code}` for the join preview. Null if missing. An expired invite is returned too: check [InvitePreview.expiresAtEpochMs] to tell "expired" from "no such code". */
    suspend fun lookupInvite(code: String): InvitePreview?

    /** Batch: group + invite + own member doc + users/{me}. Retries with a new code on collision. Returns the group id. */
    suspend fun createGroup(
        name: String,
        me: MemberStatus,
    ): String

    /** Batch: add self, own member doc, invite memberCount, users/{me}. Refuses a fourth group. */
    suspend fun joinGroup(
        inviteCode: String,
        me: MemberStatus,
    ): JoinResult

    suspend fun updateMyStatus(
        groupId: String,
        me: MemberStatus,
    )

    /** Batch: create the new invite, point the group at it, delete the old one. Returns the new code. */
    suspend fun newInviteCode(groupId: String): String

    suspend fun renameGroup(
        groupId: String,
        name: String,
    )

    /** One preset per sender per recipient per day; a second one the same day returns false. */
    suspend fun sendCheer(
        groupId: String,
        toUid: String,
        presetId: Int,
    ): Boolean

    /** Reads cheers addressed to me, then deletes them. */
    suspend fun receiveCheers(groupId: String): List<Cheer>

    suspend fun leaveGroup(groupId: String)

    /** Leaves every group, deletes my member docs and users/{me}, then deletes the anonymous Firebase user. */
    suspend fun deleteEverything()
}

sealed interface JoinResult {
    data class Joined(
        val groupId: String,
    ) : JoinResult

    /** Wrong code or the group no longer exists. */
    data object NotFound : JoinResult

    data object Expired : JoinResult

    data object Full : JoinResult

    data object TooManyGroups : JoinResult

    data object AlreadyMember : JoinResult
}
