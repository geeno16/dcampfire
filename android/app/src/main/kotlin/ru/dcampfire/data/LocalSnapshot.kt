package ru.dcampfire.data

import kotlinx.serialization.Serializable
import ru.dcampfire.api.models.BonfireCard
import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.ConfigResponse
import ru.dcampfire.api.models.InvitationRead
import ru.dcampfire.api.models.MessageRead
import ru.dcampfire.api.models.ModerationState
import ru.dcampfire.api.models.ProfileRead
import ru.dcampfire.api.models.TopicRead
import ru.dcampfire.api.models.UserBrief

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
    val blockedUsers: List<UserBrief> = emptyList(),
    val hiddenMessageIds: Set<Long> = emptySet(),
) {
    fun withMessages(bonfireId: Long, updates: Collection<MessageRead>): LocalSnapshot {
        val history =
            (messages[bonfireId].orEmpty() + updates)
                .associateBy(MessageRead::id)
                .values
                .filter(::visibleMessage)
                .sortedBy(MessageRead::id)
        return copy(messages = messages + (bonfireId to history))
    }

    fun withModeration(moderation: ModerationState): LocalSnapshot {
        val updated =
            copy(blockedUsers = moderation.blockedUsers, hiddenMessageIds = moderation.hiddenMessageIds.toSet())
        if (blockedUsers.any { previous -> updated.blockedUsers.none { it.id == previous.id } }) {
            return updated.copy(messages = emptyMap(), cursors = emptyMap())
        }
        return updated.copy(messages = messages.mapValues { (_, history) -> history.filter(updated::visibleMessage) })
    }

    private fun visibleMessage(message: MessageRead): Boolean = message.id !in hiddenMessageIds &&
        blockedUsers.none { it.id == message.author?.id }
}
