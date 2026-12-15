package com.thirtydayreset.core.remote

/**
 * Document <-> model mapping, by hand (no toObject() reflection). Field names match
 * firebase/firestore.rules and docs/data-model.md exactly; timestamps are passed as epoch millis
 * so this file has no Firebase types and runs in plain unit tests.
 */
internal object GroupMapping {
    const val STATUS_ACTIVE = "active"
    const val STATUS_PAUSED = "paused"
    const val STATUS_DONE = "done"

    fun group(
        id: String,
        data: Map<String, Any?>,
    ): Group? {
        val name = data["name"] as? String ?: return null
        val code = data["inviteCode"] as? String ?: return null
        val members = (data["memberIds"] as? List<*>)?.filterIsInstance<String>() ?: return null
        return Group(id = id, name = name, inviteCode = code, memberIds = members)
    }

    /** [lastCheckInEpochMs] is already converted from the Firestore timestamp. */
    fun memberStatus(
        data: Map<String, Any?>,
        lastCheckInEpochMs: Long?,
    ): MemberStatus? {
        val name = data["displayName"] as? String ?: return null
        val start = data["startDate"] as? String ?: return null
        val day = (data["currentDay"] as? Number)?.toInt() ?: return null
        val kept = (data["daysKept"] as? Number)?.toInt() ?: return null
        val state = state(data["status"] as? String) ?: return null
        return MemberStatus(name, start, day, kept, lastCheckInEpochMs, state)
    }

    /**
     * The fields of `members/{uid}`, exactly the set the rules allow. [lastCheckIn] is the already
     * converted value to store (a Firestore timestamp, or null before the first check-in).
     */
    fun memberFields(
        me: MemberStatus,
        lastCheckIn: Any?,
    ): Map<String, Any?> =
        mapOf(
            "displayName" to me.displayName,
            "startDate" to me.startDate,
            "currentDay" to me.currentDay,
            "daysKept" to me.daysKept,
            "lastCheckIn" to lastCheckIn,
            "status" to wire(me.state),
        )

    fun wire(state: MemberState): String =
        when (state) {
            MemberState.ACTIVE -> STATUS_ACTIVE
            MemberState.PAUSED -> STATUS_PAUSED
            MemberState.DONE -> STATUS_DONE
        }

    fun state(wire: String?): MemberState? =
        when (wire) {
            STATUS_ACTIVE -> MemberState.ACTIVE
            STATUS_PAUSED -> MemberState.PAUSED
            STATUS_DONE -> MemberState.DONE
            else -> null
        }

    fun invitePreview(
        data: Map<String, Any?>,
        expiresAtEpochMs: Long,
    ): InvitePreview? {
        val groupId = data["groupId"] as? String ?: return null
        val name = data["groupName"] as? String ?: return null
        val count = (data["memberCount"] as? Number)?.toInt() ?: return null
        return InvitePreview(groupId, name, count, expiresAtEpochMs)
    }

    /** `{YYYY-MM-DD}_{from}_{to}`: one doc per sender, recipient and day, so a second one the same day cannot be created. */
    fun cheerId(
        day: String,
        from: String,
        to: String,
    ): String = "${day}_${from}_$to"
}
