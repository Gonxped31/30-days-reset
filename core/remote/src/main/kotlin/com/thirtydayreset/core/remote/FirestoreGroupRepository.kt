package com.thirtydayreset.core.remote

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * Groups on Firestore. Every write is one batch with exactly the shape that
 * firebase/tests/firestore.rules.test.mjs exercises against firebase/firestore.rules, so the rules
 * (not this class) enforce the 5-person and 3-group limits, the 7-day invite window and the
 * "only these fields" privacy guard. Stored here: a group name, an invite code, a display name,
 * the day, days kept, a last check-in time and a status. Nothing else leaves the phone.
 */
class FirestoreGroupRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : GroupRepository {
    private val groups get() = firestore.collection("groups")
    private val invites get() = firestore.collection("invites")
    private val users get() = firestore.collection("users")

    override fun isSignedIn(): Boolean = auth.currentUser != null

    override suspend fun ensureSignedIn(): String = auth.currentUser?.uid ?: checkNotNull(auth.signInAnonymously().await().user).uid

    override fun observeMyGroups(): Flow<List<Group>> = observeMyGroupsSynced().valuesWithRetry()

    override fun observeMembers(groupId: String): Flow<List<GroupMember>> = observeMembersSynced(groupId).valuesWithRetry()

    // Metadata changes are needed to hear that the server confirmed an unchanged cached value.
    override fun observeMyGroupsSynced(): Flow<Synced<List<Group>>> =
        callbackFlow {
            val uid = ensureSignedIn()
            val registration =
                groups.whereArrayContains("memberIds", uid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        close(error)
                    } else if (snapshot != null) {
                        val list = snapshot.documents.mapNotNull { doc -> doc.data?.let { GroupMapping.group(doc.id, it) } }
                        trySend(Synced(list.sortedBy { it.name }, snapshot.metadata.isFromCache))
                    }
                }
            awaitClose { registration.remove() }
        }

    override fun observeMembersSynced(groupId: String): Flow<Synced<List<GroupMember>>> =
        callbackFlow {
            ensureSignedIn()
            val registration =
                groups.document(groupId).collection("members").addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) {
                        close(error)
                    } else if (snapshot != null) {
                        val members =
                            snapshot.documents.mapNotNull { doc ->
                                val data = doc.data ?: return@mapNotNull null
                                val last = doc.getTimestamp("lastCheckIn")?.toDate()?.time
                                GroupMapping.memberStatus(data, last)?.let { GroupMember(doc.id, it) }
                            }
                        trySend(Synced(members, snapshot.metadata.isFromCache))
                    }
                }
            awaitClose { registration.remove() }
        }

    override suspend fun lookupInvite(code: String): InvitePreview? {
        ensureSignedIn()
        if (!InviteCode.isValid(code)) return null
        return readInvite(code)
    }

    override suspend fun createGroup(
        name: String,
        me: MemberStatus,
    ): String {
        val uid = ensureSignedIn()
        var lastError: FirebaseFirestoreException? = null
        // A code that is already taken makes the batch fail; try a few new ones.
        repeat(CODE_ATTEMPTS) {
            val groupRef = groups.document()
            val code = InviteCode.generate()
            val batch = firestore.batch()
            batch.set(
                groupRef,
                mapOf(
                    "name" to name,
                    "inviteCode" to code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "memberIds" to listOf(uid),
                ),
            )
            batch.set(invites.document(code), inviteFields(groupRef.id, name, memberCount = 1))
            batch.set(groupRef.collection("members").document(uid), memberFields(me))
            batch.set(users.document(uid), mapOf("groupIds" to FieldValue.arrayUnion(groupRef.id)), SetOptions.merge())
            try {
                batch.commit().await()
                return groupRef.id
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                    e.code != FirebaseFirestoreException.Code.ALREADY_EXISTS
                ) {
                    throw e
                }
                lastError = e
            }
        }
        throw checkNotNull(lastError)
    }

    override suspend fun joinGroup(
        inviteCode: String,
        me: MemberStatus,
    ): JoinResult {
        val uid = ensureSignedIn()
        // Two tries: someone else joining at the same moment changes the member count the rules check.
        repeat(2) {
            val invite = readInvite(inviteCode) ?: return JoinResult.NotFound
            val mine = myGroupIds(uid)
            when {
                invite.expiresAtEpochMs <= clock.millis() -> return JoinResult.Expired
                invite.groupId in mine -> return JoinResult.AlreadyMember
                invite.memberCount >= MAX_MEMBERS -> return JoinResult.Full
                mine.size >= MAX_GROUPS -> return JoinResult.TooManyGroups
            }
            val groupRef = groups.document(invite.groupId)
            val batch = firestore.batch()
            batch.update(groupRef, "memberIds", FieldValue.arrayUnion(uid))
            batch.set(groupRef.collection("members").document(uid), memberFields(me))
            batch.update(invites.document(inviteCode), "memberCount", invite.memberCount + 1)
            batch.set(users.document(uid), mapOf("groupIds" to FieldValue.arrayUnion(invite.groupId)), SetOptions.merge())
            try {
                batch.commit().await()
                return JoinResult.Joined(invite.groupId)
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            }
        }
        throw IllegalStateException("The server refused the join")
    }

    override suspend fun updateMyStatus(
        groupId: String,
        me: MemberStatus,
    ) {
        val uid = ensureSignedIn()
        groups
            .document(groupId)
            .collection("members")
            .document(uid)
            .set(memberFields(me))
            .await()
    }

    override suspend fun newInviteCode(groupId: String): String {
        ensureSignedIn()
        val groupRef = groups.document(groupId)
        repeat(CODE_ATTEMPTS) {
            val group = checkNotNull(groupRef.get().await().data) { "Group not found" }
            val oldCode = group["inviteCode"] as String
            val code = InviteCode.generate()
            val batch = firestore.batch()
            batch.set(invites.document(code), inviteFields(groupId, group["name"] as String, (group["memberIds"] as List<*>).size))
            batch.update(groupRef, "inviteCode", code)
            batch.delete(invites.document(oldCode))
            try {
                batch.commit().await()
                return code
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                    e.code != FirebaseFirestoreException.Code.ALREADY_EXISTS
                ) {
                    throw e
                }
            }
        }
        throw IllegalStateException("Could not make a new invite code")
    }

    override suspend fun renameGroup(
        groupId: String,
        name: String,
    ) {
        ensureSignedIn()
        val groupRef = groups.document(groupId)
        val group = checkNotNull(groupRef.get().await().data) { "Group not found" }
        val batch = firestore.batch()
        batch.update(groupRef, "name", name)
        // Keeps the join preview truthful (the rules allow exactly these two fields to change on the invite).
        batch.update(
            invites.document(group["inviteCode"] as String),
            mapOf(
                "groupName" to name,
                "memberCount" to (group["memberIds"] as List<*>).size,
            ),
        )
        batch.commit().await()
    }

    override suspend fun sendCheer(
        groupId: String,
        toUid: String,
        presetId: Int,
    ): Boolean {
        val uid = ensureSignedIn()
        val day = LocalDate.now(clock.withZone(zone())).toString()
        val ref = groups.document(groupId).collection("cheers").document(GroupMapping.cheerId(day, uid, toUid))
        return try {
            ref.set(mapOf("from" to uid, "to" to toUid, "presetId" to presetId, "sentAt" to FieldValue.serverTimestamp())).await()
            true
        } catch (e: FirebaseFirestoreException) {
            // A second one the same day finds the doc already there, and the rules allow no updates.
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) false else throw e
        }
    }

    override suspend fun receiveCheers(groupId: String): List<Cheer> {
        val uid = ensureSignedIn()
        val snapshot =
            groups
                .document(groupId)
                .collection("cheers")
                .whereEqualTo("to", uid)
                .get()
                .await()
        if (snapshot.isEmpty) return emptyList()
        val cheers =
            snapshot.documents.mapNotNull { doc ->
                val from = doc.getString("from") ?: return@mapNotNull null
                val preset = doc.getLong("presetId")?.toInt() ?: return@mapNotNull null
                Cheer(from, preset, doc.getTimestamp("sentAt")?.toDate()?.time ?: clock.millis())
            }
        val batch = firestore.batch()
        snapshot.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
        return cheers
    }

    override suspend fun leaveGroup(groupId: String) {
        val uid = ensureSignedIn()
        val groupRef = groups.document(groupId)
        val group = groupRef.get().await().data ?: return
        val memberIds = (group["memberIds"] as? List<*>)?.filterIsInstance<String>().orEmpty()
        val inviteRef = invites.document(group["inviteCode"] as String)
        val memberRef = groupRef.collection("members").document(uid)
        val batch = firestore.batch()
        if (memberIds == listOf(uid)) {
            // The last member takes the group, its invite and their own docs with them.
            batch.delete(inviteRef)
            batch.delete(memberRef)
            batch.delete(groupRef)
        } else {
            batch.update(groupRef, "memberIds", FieldValue.arrayRemove(uid))
            batch.delete(memberRef)
            batch.update(inviteRef, "memberCount", memberIds.size - 1)
        }
        batch.set(users.document(uid), mapOf("groupIds" to FieldValue.arrayRemove(groupId)), SetOptions.merge())
        batch.commit().await()
    }

    override suspend fun deleteEverything() {
        val uid = auth.currentUser?.uid ?: return
        myGroupIds(uid).forEach { leaveGroup(it) } // a failure stops here, so nothing is left half-deleted silently
        users.document(uid).delete().await()
        auth.currentUser?.delete()?.await()
    }

    private suspend fun readInvite(code: String): InvitePreview? {
        val snapshot = invites.document(code).get().await()
        val data = snapshot.data ?: return null
        val expires = snapshot.getTimestamp("expiresAt")?.toDate()?.time ?: return null
        return GroupMapping.invitePreview(data, expires)
    }

    private suspend fun myGroupIds(uid: String): List<String> =
        (
            users
                .document(uid)
                .get()
                .await()
                .get("groupIds") as? List<*>
        )?.filterIsInstance<String>().orEmpty()

    private fun memberFields(me: MemberStatus): Map<String, Any?> =
        GroupMapping.memberFields(me, me.lastCheckInEpochMs?.let { Timestamp(Date(it)) })

    private fun inviteFields(
        groupId: String,
        name: String,
        memberCount: Int,
    ): Map<String, Any> =
        mapOf(
            "groupId" to groupId,
            "groupName" to name,
            "memberCount" to memberCount,
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to Timestamp(Date(clock.millis() + INVITE_VALID_MS)),
        )

    /**
     * A listener that ended because the network or the service was briefly unavailable starts again
     * after a pause. Any other error (for example a group I just left) ends the flow quietly: the
     * last value stays on screen and nothing crashes the collector.
     */
    private fun <T> Flow<Synced<T>>.valuesWithRetry(): Flow<T> =
        map { it.value }
            .distinctUntilChanged()
            .retryWhen { cause, attempt ->
                val transient =
                    cause is FirebaseNetworkException ||
                        (cause is FirebaseFirestoreException && cause.code in TRANSIENT_CODES)
                if (transient) delay(minOf(MAX_RETRY_DELAY_MS, RETRY_BASE_MS shl minOf(attempt.toInt(), 5)))
                transient
            }.catch { }

    private companion object {
        const val MAX_MEMBERS = 5
        const val MAX_GROUPS = 3
        const val CODE_ATTEMPTS = 3
        const val INVITE_VALID_MS = 7L * 24 * 60 * 60 * 1000
        val TRANSIENT_CODES =
            setOf(
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.ABORTED,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            )
        const val RETRY_BASE_MS = 1_000L
        const val MAX_RETRY_DELAY_MS = 30_000L
    }
}
