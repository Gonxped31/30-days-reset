package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.remote.GroupRepository
import kotlinx.coroutines.flow.first

/** A kind word that arrived: who sent it and which preset (an index into the fixed list in strings.xml). */
data class ReceivedKindWord(
    val fromName: String,
    val presetId: Int,
)

/**
 * Collects kind words addressed to me. Each is read once and removed from the server, so it can be
 * shown as a notification exactly once. Only a preset number and the sender's name travel; there is no free text.
 */
class KindWordInbox(
    private val groups: GroupRepository,
) {
    suspend fun collect(): List<ReceivedKindWord> {
        if (!groups.isSignedIn()) return emptyList()
        return groups.observeMyGroups().first().flatMap { group ->
            val names = groups.observeMembers(group.id).first().associate { it.uid to it.status.displayName }
            runCatching { groups.receiveCheers(group.id) }
                .getOrDefault(emptyList())
                .filter { it.presetId in 0..3 }
                .map { ReceivedKindWord(names[it.fromUid] ?: return@map null, it.presetId) }
                .filterNotNull()
        }
    }
}
