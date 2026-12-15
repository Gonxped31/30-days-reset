package com.thirtydayreset.core.remote

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * A [GroupRepository] that lives in memory. It follows the same limits as firebase/firestore.rules
 * (5 people per group, 3 groups per person, invite codes valid for 7 days, one kind word per
 * sender, recipient and day), so screens and view models can be built and tested without a
 * Firebase project. Nothing is stored: it is empty again after a restart.
 *
 * Only one signed-in person exists ([myUid]). Other members are added with [addFriend].
 */
class InMemoryGroupRepository(
    private val now: () -> Instant = { Instant.now() },
    val myUid: String = "me",
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val newCode: () -> String = InviteCode::generate,
) : GroupRepository {
    private data class Stored(
        val group: Group,
        val members: Map<String, MemberStatus>,
        val inviteExpiresAt: Long,
    )

    private data class StoredCheer(
        val groupId: String,
        val day: String,
        val cheer: Cheer,
        val toUid: String,
    )

    private val groups = MutableStateFlow<Map<String, Stored>>(emptyMap())
    private val cheers = MutableStateFlow<List<StoredCheer>>(emptyList())

    override fun isSignedIn(): Boolean = true

    override suspend fun ensureSignedIn(): String = myUid

    override fun observeMyGroups(): Flow<List<Group>> =
        groups.map { all ->
            all.values
                .filter { myUid in it.group.memberIds }
                .map { it.group }
                .sortedBy { it.name }
        }

    override fun observeMembers(groupId: String): Flow<List<GroupMember>> =
        groups.map { all -> all[groupId]?.members?.map { (uid, status) -> GroupMember(uid, status) }.orEmpty() }

    override suspend fun lookupInvite(code: String): InvitePreview? {
        val stored = groups.value.values.firstOrNull { it.group.inviteCode == code } ?: return null
        return InvitePreview(stored.group.id, stored.group.name, stored.group.memberIds.size, stored.inviteExpiresAt)
    }

    override suspend fun createGroup(
        name: String,
        me: MemberStatus,
    ): String {
        require(name.length in 1..GROUP_NAME_MAX) { "Group name must be 1-$GROUP_NAME_MAX characters" }
        require(me.displayName.length in 1..DISPLAY_NAME_MAX) { "Display name must be 1-$DISPLAY_NAME_MAX characters" }
        check(groupCount() < MAX_GROUPS) { "Already in $MAX_GROUPS groups" }
        val id = newId()
        groups.value += id to
            Stored(
                group = Group(id, name, uniqueCode(), listOf(myUid)),
                members = mapOf(myUid to me),
                inviteExpiresAt = newExpiry(),
            )
        return id
    }

    override suspend fun joinGroup(
        inviteCode: String,
        me: MemberStatus,
    ): JoinResult {
        val stored = groups.value.values.firstOrNull { it.group.inviteCode == inviteCode } ?: return JoinResult.NotFound
        return when {
            expired(stored) -> JoinResult.Expired
            myUid in stored.group.memberIds -> JoinResult.AlreadyMember
            stored.group.memberIds.size >= MAX_MEMBERS -> JoinResult.Full
            groupCount() >= MAX_GROUPS -> JoinResult.TooManyGroups
            else -> {
                put(
                    stored.copy(
                        group = stored.group.copy(memberIds = stored.group.memberIds + myUid),
                        members =
                            stored.members + (myUid to me),
                    ),
                )
                JoinResult.Joined(stored.group.id)
            }
        }
    }

    override suspend fun updateMyStatus(
        groupId: String,
        me: MemberStatus,
    ) {
        val stored = mine(groupId)
        put(stored.copy(members = stored.members + (myUid to me)))
    }

    override suspend fun newInviteCode(groupId: String): String {
        val stored = mine(groupId)
        val code = uniqueCode()
        put(stored.copy(group = stored.group.copy(inviteCode = code), inviteExpiresAt = newExpiry()))
        return code
    }

    override suspend fun renameGroup(
        groupId: String,
        name: String,
    ) {
        require(name.length in 1..GROUP_NAME_MAX) { "Group name must be 1-$GROUP_NAME_MAX characters" }
        val stored = mine(groupId)
        put(stored.copy(group = stored.group.copy(name = name)))
    }

    override suspend fun sendCheer(
        groupId: String,
        toUid: String,
        presetId: Int,
    ): Boolean {
        val stored = mine(groupId)
        require(toUid != myUid && toUid in stored.group.memberIds) { "Recipient is not another member of the group" }
        val at = now()
        val day = at.atOffset(ZoneOffset.UTC).toLocalDate().toString()
        if (cheers.value.any { it.groupId == groupId && it.day == day && it.cheer.fromUid == myUid && it.toUid == toUid }) return false
        cheers.value += StoredCheer(groupId, day, Cheer(myUid, presetId, at.toEpochMilli()), toUid)
        return true
    }

    override suspend fun receiveCheers(groupId: String): List<Cheer> {
        val mineToRead = cheers.value.filter { it.groupId == groupId && it.toUid == myUid }
        cheers.value -= mineToRead.toSet()
        return mineToRead.map { it.cheer }
    }

    override suspend fun leaveGroup(groupId: String) {
        val stored = mine(groupId)
        val remaining = stored.group.memberIds - myUid
        if (remaining.isEmpty()) {
            groups.value -= groupId
        } else {
            put(stored.copy(group = stored.group.copy(memberIds = remaining), members = stored.members - myUid))
        }
    }

    override suspend fun deleteEverything() {
        groups.value.keys
            .filter {
                myUid in
                    groups.value
                        .getValue(it)
                        .group.memberIds
            }.forEach { leaveGroup(it) }
    }

    /** For tests and previews: a group started by someone else. Returns the group id; read its code from the invite lookup of a known code. */
    fun seedGroupOwnedBy(
        name: String,
        ownerUid: String,
        owner: MemberStatus,
    ): Group {
        val id = newId()
        val group = Group(id, name, uniqueCode(), listOf(ownerUid))
        put(Stored(group, mapOf(ownerUid to owner), newExpiry()))
        return group
    }

    /** For tests and previews: a kind word that [fromUid] sent to me, waiting to be received. */
    fun seedCheerForMe(
        groupId: String,
        fromUid: String,
        presetId: Int,
    ) {
        val at = now()
        cheers.value +=
            StoredCheer(groupId, at.atOffset(ZoneOffset.UTC).toLocalDate().toString(), Cheer(fromUid, presetId, at.toEpochMilli()), myUid)
    }

    /** For tests and previews: puts another person into a group, ignoring invite codes. */
    fun addFriend(
        groupId: String,
        uid: String,
        status: MemberStatus,
    ) {
        val stored = groups.value.getValue(groupId)
        check(stored.group.memberIds.size < MAX_MEMBERS) { "Group is full" }
        put(stored.copy(group = stored.group.copy(memberIds = stored.group.memberIds + uid), members = stored.members + (uid to status)))
    }

    private fun put(stored: Stored) {
        groups.value += stored.group.id to stored
    }

    private fun mine(groupId: String): Stored {
        val stored = groups.value[groupId]
        check(stored != null && myUid in stored.group.memberIds) { "Not a member of this group" }
        return stored
    }

    private fun groupCount(): Int = groups.value.values.count { myUid in it.group.memberIds }

    private fun expired(stored: Stored): Boolean = now().toEpochMilli() >= stored.inviteExpiresAt

    private fun newExpiry(): Long = now().toEpochMilli() + INVITE_VALID_MS

    private fun uniqueCode(): String {
        val taken =
            groups.value.values
                .map { it.group.inviteCode }
                .toSet()
        repeat(CODE_ATTEMPTS) {
            val code = newCode()
            if (code !in taken) return code
        }
        error("Could not find a free invite code")
    }

    companion object {
        const val MAX_MEMBERS = 5
        const val MAX_GROUPS = 3
        const val GROUP_NAME_MAX = 30
        const val DISPLAY_NAME_MAX = 20
        const val INVITE_VALID_MS = 7L * 24 * 60 * 60 * 1000
        private const val CODE_ATTEMPTS = 10
    }
}
