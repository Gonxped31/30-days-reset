package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.GroupRepository
import kotlinx.coroutines.flow.first

/**
 * Pushes my day and days kept to every group I am in, under the name I chose in each. Runs after a
 * check-in or any change to the reset. Does nothing for someone who has no group account, so it never
 * signs anyone in by itself.
 */
class GroupStatusSync(
    private val groups: GroupRepository,
    private val myStatus: MyStatusSource,
) {
    suspend fun publishAll() {
        if (!groups.isSignedIn()) return
        val uid = groups.ensureSignedIn()
        groups.observeMyGroups().first().forEach { group ->
            val name =
                groups
                    .observeMembers(group.id)
                    .first()
                    .firstOrNull { it.uid == uid }
                    ?.status
                    ?.displayName ?: return@forEach
            val status = myStatus.statusFor(name) ?: return@forEach
            runCatching { groups.updateMyStatus(group.id, status) }
        }
    }
}
