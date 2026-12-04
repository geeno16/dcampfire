package ru.dcampfire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dcampfire.api.models.BonfireCard
import ru.dcampfire.api.models.InvitationRead
import ru.dcampfire.api.models.TopicRead
import ru.dcampfire.client.CampfireClient

@Composable
internal fun InvitationTile(
    invitation: InvitationRead,
    api: CampfireClient,
    enabled: Boolean,
    onJoin: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Cream),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Avatar(
                    api,
                    invitation.owner.nickname,
                    invitation.owner.avatarUrl,
                    Modifier.size(42.dp),
                    ring = Color.Transparent,
                    fill = NightPanel,
                    initialsSize = 13.sp,
                )
                Text(
                    "${invitation.owner.nickname} зовёт вас в «${invitation.bonfire.name}»",
                    Modifier.weight(1f),
                    color = Ink,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            BonfireTopicTags(invitation.bonfire.topics, containerColor = Ink.copy(alpha = .08f), contentColor = Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPill("Принять", onJoin, Modifier.weight(3f), enabled, Ink, Cream)
                ActionPill(
                    "Отклонить",
                    onDecline,
                    Modifier.weight(2f),
                    enabled,
                    Color(0xFFD6C5AC),
                    Ink,
                )
            }
        }
    }
}

@Composable
internal fun BonfireTile(
    card: BonfireCard,
    badge: String,
    capacity: Int,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    join: (() -> Unit)? = null,
    enabled: Boolean = true,
    onReport: (() -> Unit)? = null,
) {
    val cardModifier = if (onOpen == null) modifier else modifier.clickable(onClick = onOpen)
    Card(
        cardModifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = .92f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FireTile(fireColor(card.color))
                BonfireSummary(card, badge, capacity, Modifier.weight(1f))
                if (onReport != null) ModerationMenu(onReport = onReport)
            }
            BonfireTopicTags(card.topics)
            if (join != null) {
                ActionPill(
                    "Подсесть к костру",
                    join,
                    Modifier.fillMaxWidth(),
                    enabled,
                    Color(0xFF3D3028),
                    Cream,
                )
            }
        }
    }
}

@Composable
private fun BonfireSummary(card: BonfireCard, badge: String, capacity: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                card.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val isMember = badge == "УЧАСТНИК"
            Text(
                badge,
                Modifier.clip(CircleShape)
                    .background(if (isMember) Color(0xFF3D3028) else Cream)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                color = if (isMember) Cream else Ink,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        val access = if (card.isOpen) "Открытый" else "Закрытый"
        Text(
            "${card.membersCount} из $capacity  ·  $access",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BonfireTopicTags(
    topics: List<TopicRead>,
    modifier: Modifier = Modifier,
    containerColor: Color = Cream.copy(alpha = .1f),
    contentColor: Color = Cream,
) {
    if (topics.isEmpty()) return

    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        topics.forEach { topic ->
            Text(
                topic.name,
                Modifier.background(containerColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
