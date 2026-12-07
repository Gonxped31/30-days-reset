package com.thirtydayreset.core.remote

import kotlinx.coroutines.flow.Flow

/**
 * The complete list of what one user shares with their group. Adding a field here means:
 * update firebase/firestore.rules (keys().hasOnly), its tests, docs/data-model.md,
 * docs/privacy.md and the Data safety answers. See CONTRIBUTING.md, "Changing Firestore rules".
 */
data class MemberStatus(
    val displayName: String,
    /** ISO-8601 local date the reset started, e.g. "2027-01-02". */
    val startDate: String,
    val currentDay: Int,
    val streak: Int,
    /** Server timestamp of the last check-in, as epoch millis; null before the first. */
    val lastCheckInEpochMs: Long?,
)

data class Group(
    /** Equals the invite code (ADR-0012). */
    val id: String,
    val name: String,
    val memberIds: List<String>,
)

data class GroupMember(
    val uid: String,
    val status: MemberStatus,
)

interface GroupRepository {
    /** Silent anonymous sign-in; returns the uid. Idempotent. */
    suspend fun ensureSignedIn(): String

    fun observeMyGroups(): Flow<List<Group>>

    fun observeMembers(groupId: String): Flow<List<GroupMember>>

    /** Creates a group with a fresh invite code, retrying on collision. Returns the group id. */
    suspend fun createGroup(
        name: String,
        me: MemberStatus,
    ): String

    suspend fun joinGroup(
        inviteCode: String,
        me: MemberStatus,
    ): JoinResult

    suspend fun updateMyStatus(
        groupId: String,
        me: MemberStatus,
    )

    suspend fun leaveGroup(groupId: String)

    /** Leaves every group, deletes my member docs, then deletes the anonymous Firebase user. */
    suspend fun deleteEverything()
}

sealed interface JoinResult {
    data class Joined(
        val groupId: String,
    ) : JoinResult

    /** Wrong code, or the group no longer exists. Rules cannot tell these apart to a non-member. */
    data object NotFoundOrFull : JoinResult

    data object AlreadyMember : JoinResult
}
