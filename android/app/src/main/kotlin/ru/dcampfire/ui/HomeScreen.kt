package ru.dcampfire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dcampfire.AppState
import ru.dcampfire.ModerationActions
import ru.dcampfire.R
import ru.dcampfire.api.models.ProfileRead
import ru.dcampfire.api.models.ReportTarget
import ru.dcampfire.client.CampfireClient

private const val DEFAULT_BONFIRE_CAPACITY = 5
private val PluralCommonTopics = 2..4

@Composable
internal fun HomeScreen(
    state: AppState,
    api: CampfireClient,
    snackbarHostState: SnackbarHostState,
    onProfile: () -> Unit,
    onTopics: () -> Unit,
    onRefresh: () -> Unit,
    onJoin: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onOpen: (Long) -> Unit,
    onCreate: () -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val profile = state.data.profile
    val maxBonfires = state.limits?.userBonfiresMax ?: 5
    val capacity = state.limits?.bonfireCapacity ?: DEFAULT_BONFIRE_CAPACITY
    val canJoin = !state.busy && state.data.mine.size < maxBonfires
    var discovery by rememberSaveable { mutableStateOf(false) }
    val showDiscoveryStatus = discovery && state.data.recommended.isEmpty()
    val showDiscoveryWarning = discovery && state.recommendationsUnavailable && !state.refreshing && !state.offline
    LaunchedEffect(snackbarHostState, showDiscoveryWarning) {
        if (showDiscoveryWarning) snackbarHostState.showSnackbar("Не удалось обновить подборку.")
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(top = 30.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HomeHeader(
                    profile,
                    api,
                    onProfile = onProfile,
                    onTopics = onTopics,
                )
                Spacer(Modifier.height(20.dp))
                SegmentedTabs("Мои костры", "Найти костёр", !discovery) { discovery = !it }
                Spacer(Modifier.height(6.dp))
            }
            if (showDiscoveryStatus) {
                item {
                    DiscoveryStatus(
                        refreshing = state.refreshing,
                        onRefresh = onRefresh,
                    )
                }
            } else if (discovery) {
                recommendedBonfires(state, capacity, canJoin, onJoin, moderation)
            } else {
                myBonfires(state, api, onJoin, onDecline, onOpen)
            }
            if (!showDiscoveryStatus) {
                item {
                    TextButton(onClick = onRefresh, enabled = !state.refreshing) {
                        Text("Обновить список", color = Muted)
                    }
                }
            }
        }
        if (!discovery) {
            CreateBonfireFooter(state.data.mine.size, maxBonfires, canJoin, onCreate)
        }
    }
}

private fun LazyListScope.recommendedBonfires(
    state: AppState,
    capacity: Int,
    canJoin: Boolean,
    onJoin: (Long) -> Unit,
    moderation: ModerationActions,
) {
    val profile = state.data.profile
    item {
        Text(
            "Открытые костры со свободными местами, ближе к вашим темам — выше",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    items(state.data.recommended, key = { "find-${it.id}" }) { card ->
        val common =
            card.topics.count { topic ->
                profile?.topics?.any { it.id == topic.id } == true
            }
        val overlap =
            when (common) {
                1 -> "1 общая"
                in PluralCommonTopics -> "$common общие"
                else -> "$common общих"
            }
        BonfireTile(
            card,
            overlap,
            capacity,
            join = { onJoin(card.id) },
            enabled = canJoin,
            onReport = { moderation.openReport(ReportTarget.BONFIRE, card.id) },
        )
    }
}

private fun LazyListScope.myBonfires(
    state: AppState,
    api: CampfireClient,
    onJoin: (Long) -> Unit,
    onDecline: (Long) -> Unit,
    onOpen: (Long) -> Unit,
) {
    val profile = state.data.profile
    val capacity = state.limits?.bonfireCapacity ?: DEFAULT_BONFIRE_CAPACITY
    items(state.data.invitations, key = { "invite-${it.bonfire.id}" }) { invitation ->
        InvitationTile(
            invitation,
            api,
            enabled = !state.busy,
            onJoin = { onJoin(invitation.bonfire.id) },
            onDecline = { onDecline(invitation.bonfire.id) },
        )
    }
    items(state.data.mine, key = { "mine-${it.id}" }) { card ->
        val role = if (card.ownerId == profile?.id) "ХОЗЯИН" else "УЧАСТНИК"
        BonfireTile(card, role, capacity, onOpen = { onOpen(card.id) })
    }
    if (state.data.mine.isEmpty()) {
        item { Text("Здесь появятся ваши костры.", color = Muted) }
    }
}

@Composable
private fun CreateBonfireFooter(
    count: Int,
    maxBonfires: Int,
    canJoin: Boolean,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Primary("+  Разжечь костёр", enabled = canJoin, onClick = onCreate)
        Text(
            if (count >= maxBonfires) {
                "Вы уже в $maxBonfires кострах. Сначала покиньте один из них."
            } else {
                "$count из $maxBonfires костров"
            },
            modifier =
                Modifier.align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 12.dp),
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun HomeHeader(
    profile: ProfileRead?,
    api: CampfireClient,
    onProfile: () -> Unit,
    onTopics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Доброй ночи,", color = Muted, style = MaterialTheme.typography.bodyLarge)
                Text(
                    profile?.nickname ?: "Путник",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.clip(CircleShape).clickable(onClick = onProfile).semantics {
                    contentDescription = "Профиль"
                },
            ) {
                Avatar(api, profile?.nickname.orEmpty(), profile?.avatarUrl, Modifier.size(50.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(42.dp)
                    .clip(CircleShape)
                    .background(NightPanel)
                    .clickable(onClick = onTopics)
                    .semantics { contentDescription = "Изменить темы" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_edit), contentDescription = "Изменить темы")
            }
            profile?.topics.orEmpty().forEach { topic ->
                Text(
                    topic.name,
                    modifier =
                        Modifier.clip(CircleShape)
                            .background(NightPanel)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
