package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What a member row shows (FR-06). Derived from what the friend shares; "missed" is never stored. */
enum class MemberBadge { CHECKED_IN, NOT_YET, MISSED_YESTERDAY, DONE, PAUSED }

data class MemberRow(
    val uid: String,
    val name: String,
    val isMe: Boolean,
    val day: Int,
    val daysKept: Int,
    val badge: MemberBadge,
)

/**
 * Turns a shared status into a badge, as seen on the viewer's [today] (a program day, see [ProgramDay]).
 * Checked in today wins over everything active. A friend on day 2 or later whose last check-in is not
 * yesterday or today missed yesterday. Day 1 has no yesterday.
 */
fun badgeFor(
    status: MemberStatus,
    today: LocalDate,
    zone: ZoneId,
): MemberBadge {
    when (status.state) {
        MemberState.DONE -> return MemberBadge.DONE
        MemberState.PAUSED -> return MemberBadge.PAUSED
        MemberState.ACTIVE -> Unit
    }
    val last = status.lastCheckInEpochMs?.let { ProgramDay.dateOf(Instant.ofEpochMilli(it), zone) }
    return when {
        last == today -> MemberBadge.CHECKED_IN
        status.currentDay >= 2 && last != today.minusDays(1) -> MemberBadge.MISSED_YESTERDAY
        else -> MemberBadge.NOT_YET
    }
}

/** You first, then everyone else by name (case-insensitive). */
fun memberRows(
    members: List<Pair<String, MemberStatus>>,
    myUid: String,
    today: LocalDate,
    zone: ZoneId,
): List<MemberRow> =
    members
        .map { (uid, status) ->
            MemberRow(uid, status.displayName, uid == myUid, status.currentDay, status.daysKept, badgeFor(status, today, zone))
        }.sortedWith(compareBy<MemberRow>({ !it.isMe }, { it.name.lowercase() }, { it.uid }))
