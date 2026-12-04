package ru.dcampfire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.filterNotNull
import ru.dcampfire.AppState
import ru.dcampfire.ModerationActions
import ru.dcampfire.R
import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.MessageRead
import ru.dcampfire.api.models.ReportTarget
import ru.dcampfire.client.CampfireClient

private val MessageTime = DateTimeFormatter.ofPattern("HH:mm")
private const val HISTORY_PREFETCH_DISTANCE = 5

@Composable
internal fun ChatScreen(
    state: AppState,
    api: CampfireClient,
    onBack: () -> Unit,
    onMembers: () -> Unit,
    onEdit: () -> Unit,
    onLoadOlder: suspend (Long, Long) -> Unit,
    onSend: (String) -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val detail = state.selected
    val owner = detail != null && detail.ownerId == state.data.profile?.id
    Box(modifier.fillMaxSize()) {
        Fire(
            Modifier.size(240.dp).align(Alignment.BottomCenter).padding(bottom = 38.dp).alpha(.78f),
            detail?.color?.let(::fireColor) ?: Orange,
        )
        Column(Modifier.fillMaxSize().imePadding().background(Color(0x3308080C))) {
            ChatHeader(detail, api, state.busy, owner, onBack, onMembers, onEdit, moderation)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                var detailsHeight by remember { mutableIntStateOf(0) }
                val topInset = if (detail != null) with(LocalDensity.current) { detailsHeight.toDp() } else 0.dp
                key(state.selectedId) {
                    ChatTimeline(state, api, onLoadOlder, topInset, moderation)
                }
                if (detail != null) {
                    ChatDetails(detail, Modifier.align(Alignment.TopCenter).onSizeChanged { detailsHeight = it.height })
                }
            }
            MessageComposer(state, onSend)
        }
    }
}

@Composable
private fun ChatHeader(
    detail: BonfireDetail?,
    api: CampfireClient,
    busy: Boolean,
    owner: Boolean,
    onBack: () -> Unit,
    onMembers: () -> Unit,
    onEdit: () -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 16.dp)
            .clip(CircleShape)
            .background(Panel)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier =
                Modifier.size(42.dp).background(Color(0xFF3D3028), CircleShape).semantics {
                    contentDescription = "Назад"
                },
        ) {
            Text("‹", style = MaterialTheme.typography.headlineSmall)
        }
        Column(
            Modifier.weight(1f)
                .clickable(enabled = owner, onClick = onEdit)
                .padding(start = 8.dp),
        ) {
            Text(
                detail?.name ?: "Загружаем костёр…",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold,
            )
            Text(
                detail?.topics.orEmpty().joinToString(" · ") { it.name },
                color = Muted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (detail != null) {
            ChatHeaderActions(detail, api, busy, owner, onMembers, onEdit, moderation)
        }
    }
}

@Composable
private fun ChatHeaderActions(
    detail: BonfireDetail,
    api: CampfireClient,
    busy: Boolean,
    owner: Boolean,
    onMembers: () -> Unit,
    onEdit: () -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(CircleShape)
                .background(Color(0xFF342922))
                .clickable(onClick = onMembers)
                .semantics { contentDescription = "Участники, ${detail.membersCount}" }
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            detail.members.take(3).forEach { member ->
                Avatar(
                    api,
                    member.nickname,
                    member.avatarUrl,
                    Modifier.size(25.dp),
                    ring = Cream.copy(alpha = .32f),
                    initialsSize = 9.sp,
                )
            }
            Text(
                "${detail.membersCount}",
                Modifier.padding(horizontal = 4.dp),
                color = Cream,
            )
        }
        if (owner) {
            Box(Modifier.padding(start = 3.dp)) {
                IconButton(onClick = onEdit, modifier = Modifier.size(42.dp), enabled = !busy) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = "Редактировать костёр")
                }
            }
        } else {
            ModerationMenu(onReport = { moderation.openReport(ReportTarget.BONFIRE, detail.id) })
        }
    }
}

@Composable
private fun ChatDetails(detail: BonfireDetail, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val album = detail.album
        if (album == null) {
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                "♫ ${album.title ?: "Альбом"}",
                modifier =
                    Modifier.weight(1f)
                        .clip(CircleShape)
                        .background(Panel)
                        .clickable(role = Role.Button) { openAlbum(context, album.url) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Text(
            if (detail.isOpen) "Открытый" else "Закрытый",
            modifier =
                Modifier.clip(CircleShape)
                    .background(Panel)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            color = Cream,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun ChatTimeline(
    state: AppState,
    api: CampfireClient,
    onLoadOlder: suspend (Long, Long) -> Unit,
    topInset: Dp,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val messages = state.messages
    val newest = messages.lastOrNull()?.id
    var previousNewest by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(newest) {
        val anchor = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }
        if (previousNewest != null && anchor?.key == previousNewest && list.firstVisibleItemScrollOffset == 0) {
            list.requestScrollToItem(0)
        }
        previousNewest = newest
    }
    val loadingOlder = rememberLoadingOlder(state, list, onLoadOlder)
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.matchParentSize(),
            reverseLayout = true,
            contentPadding = PaddingValues(start = 16.dp, top = topInset + 12.dp, end = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
        ) {
            items(messages.asReversed(), key = { it.id }) { message ->
                MessageBubble(message, state.data.profile?.id, api, moderation)
            }
            if (messages.isEmpty() && state.selected != null) {
                item {
                    Text("Пока тихо. Расскажите что-нибудь первым.", color = Muted)
                }
            }
        }
        if (loadingOlder) {
            CircularProgressIndicator(
                Modifier.align(Alignment.TopCenter).padding(top = topInset + 12.dp).size(20.dp),
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun rememberLoadingOlder(
    state: AppState,
    list: LazyListState,
    onLoadOlder: suspend (Long, Long) -> Unit,
): Boolean {
    val id = state.selectedId ?: return false
    val currentState by rememberUpdatedState(state)
    val loadOlder by rememberUpdatedState(onLoadOlder)
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(id, list) {
        snapshotFlow {
            val chat = currentState
            val lastVisibleIndex = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            chat.messages.firstOrNull()?.id?.takeIf {
                chat.canLoadOlder && !chat.busy && !chat.refreshing && !chat.offline &&
                    lastVisibleIndex >= chat.messages.size - HISTORY_PREFETCH_DISTANCE
            }
        }.filterNotNull().collect { beforeId ->
            loading = true
            try {
                loadOlder(id, beforeId)
            } finally {
                loading = false
            }
        }
    }
    return loading
}

@Composable
private fun MessageComposer(state: AppState, onSend: (String) -> Unit, modifier: Modifier = Modifier) {
    var body by rememberSaveable(state.selectedId) { mutableStateOf("") }
    val remaining = secondsUntil(state.nextMessageAt)
    var lastSentRevision by remember { mutableIntStateOf(state.sentRevision) }
    LaunchedEffect(state.sentRevision) {
        if (state.sentRevision != lastSentRevision) {
            body = ""
            lastSentRevision = state.sentRevision
        }
    }
    Row(
        modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Panel)
            .padding(end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            body,
            {
                if (
                    Character.codePointCount(it, 0, it.length) <=
                    (state.limits?.messageMaxLength ?: 1000)
                ) {
                    body = it
                }
            },
            Modifier.weight(1f),
            placeholder = { Text("Расскажите что-нибудь…", color = Muted) },
            maxLines = 5,
            keyboardOptions = KeyboardOptions(hintLocales = RussianInputLocales),
            shape = CircleShape,
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = Cream,
                ),
        )
        SendMessageButton(
            remaining,
            enabled = !state.busy && !state.offline && remaining == 0 && body.isNotBlank() && state.selected != null,
            onClick = { onSend(body) },
        )
    }
}

@Composable
private fun SendMessageButton(remaining: Int, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(46.dp).background(Cream, CircleShape).semantics {
            contentDescription = "Отправить сообщение"
        },
    ) {
        Text(
            if (remaining > 0) "$remaining" else "↑",
            color = Ink,
            fontSize = if (remaining > 0) 15.sp else 24.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MessageBubble(
    message: MessageRead,
    profileId: Long?,
    api: CampfireClient,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val author = message.author
    val own = author != null && author.id == profileId
    val secondaryColor = if (own) Color(0xFF594834) else Muted
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement =
            Arrangement.spacedBy(8.dp, if (own) Alignment.End else Alignment.Start),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!own) {
            Avatar(
                api,
                author?.nickname ?: "?",
                author?.avatarUrl,
                Modifier.size(31.dp),
                ring = Color.Transparent,
                initialsSize = 10.sp,
            )
        }
        Column(
            Modifier.weight(1f, fill = false)
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (own) Cream else Panel)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                author?.nickname ?: "Удалённый аккаунт",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor,
            )
            Text(message.body, color = if (own) Color(0xFF241B13) else Color(0xFFF7F0E7))
            Text(
                message.createdAt.atZoneSameInstant(ZoneId.systemDefault()).format(MessageTime),
                Modifier.align(Alignment.End),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor,
            )
        }
        if (own) {
            Avatar(
                api,
                author.nickname,
                author.avatarUrl,
                Modifier.size(31.dp),
                ring = Cream,
                initialsSize = 10.sp,
            )
        } else {
            ModerationMenu(
                onReport = { moderation.openReport(ReportTarget.MESSAGE, message.id) },
                onBlock = author?.let { { moderation.toggleBlock(it.id) } },
            )
        }
    }
}
