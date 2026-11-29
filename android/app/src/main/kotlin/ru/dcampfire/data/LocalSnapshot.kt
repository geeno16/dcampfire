package ru.dcampfire.data

import kotlinx.serialization.Serializable
import ru.dcampfire.api.models.BonfireCard
import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.ConfigResponse
import ru.dcampfire.api.models.InvitationRead
import ru.dcampfire.api.models.MessageRead
import ru.dcampfire.api.models.ProfileRead
import ru.dcampfire.api.models.TopicRead

@Serializable
data class LocalSnapshot(
    val profile: ProfileRead? = null,
    val config: ConfigResponse? = null,
    val topics: List<TopicRead> = emptyList(),
    val mine: List<BonfireCard> = emptyList(),
    val recommended: List<BonfireCard> = emptyList(),
    val invitations: List<InvitationRead> = emptyList(),
    val details: Map<Long, BonfireDetail> = emptyMap(),
    val messages: Map<Long, List<MessageRead>> = emptyMap(),
    val cursors: Map<Long, Long> = emptyMap(),
) {
    fun withMessages(bonfireId: Long, updates: Collection<MessageRead>): LocalSnapshot {
        val history =
            (messages[bonfireId].orEmpty() + updates)
                .associateBy(MessageRead::id)
                .values
                .sortedBy(MessageRead::id)
        return copy(messages = messages + (bonfireId to history))
    }
}
