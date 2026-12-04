package ru.dcampfire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dcampfire.AppState
import ru.dcampfire.ModerationActions
import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.ReportTarget
import ru.dcampfire.client.CampfireClient

@Composable
internal fun MembersScreen(
    state: AppState,
    api: CampfireClient,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLeave: (Long) -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val detail = state.selected
    var leaving by remember { mutableStateOf(false) }
    Box(modifier.fillMaxSize()) {
        MembersHeader(detail, onBack)
        MembersPanel(state, api, onEdit, { leaving = true }, moderation, Modifier.align(Alignment.BottomCenter))
        if (leaving) {
            LeaveBonfireDialog(
                { leaving = false },
                {
                    leaving = false
                    state.data.profile?.id?.let(onLeave)
                },
            )
        }
    }
}

@Composable
private fun MembersHeader(detail: BonfireDetail?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .clip(CircleShape)
            .background(Panel.copy(alpha = .76f))
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(42.dp).background(NightPanel, CircleShape),
        ) {
            Text(
                "‹",
                style = MaterialTheme.typography.headlineSmall,
                modifier =
                    Modifier.semantics {
                        contentDescription = "Назад"
                    },
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                detail?.name.orEmpty(),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail?.topics.orEmpty().joinToString(" · ") { it.name },
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        detail?.let {
            Text(
                if (it.isOpen) "Открытый" else "Закрытый",
                Modifier.padding(horizontal = 10.dp),
                color = Muted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun MembersPanel(
    state: AppState,
    api: CampfireClient,
    onEdit: () -> Unit,
    onRequestLeave: () -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val detail = state.selected
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxWidth()
            .fillMaxHeight(.65f)
            .background(Color(0xFF16110D), RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Spacer(
            Modifier.align(Alignment.CenterHorizontally)
                .size(36.dp, 4.dp)
                .background(Color(0xFF694A36), CircleShape),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("У костра", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text(
                "${detail?.membersCount ?: 0} / ${state.limits?.bonfireCapacity ?: 5}",
                color = Cream,
            )
        }
        MemberList(state, api, moderation)
        detail?.album?.let { album ->
            ActionPill(
                "♫  ${album.title ?: "Альбом"} в Яндекс Музыке",
                { openAlbum(context, album.url) },
                Modifier.fillMaxWidth(),
                containerColor = Panel,
                contentColor = Cream,
            )
        }
        if (detail != null && detail.ownerId == state.data.profile?.id) {
            ActionPill("Настройки костра", {
                onEdit()
            }, Modifier.fillMaxWidth(), !state.busy, Panel, Cream)
        } else if (detail != null) {
            ActionPill(
                "Покинуть костёр",
                onRequestLeave,
                Modifier.fillMaxWidth(),
                !state.busy,
                Color(0xFF392520),
                ErrorColor,
            )
        }
    }
}

@Composable
private fun MemberList(
    state: AppState,
    api: CampfireClient,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
) {
    val detail = state.selected
    Column(
        modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        detail?.members.orEmpty().forEachIndexed { index, member ->
            val isSelf = member.id == state.data.profile?.id
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    api,
                    member.nickname,
                    member.avatarUrl,
                    Modifier.size(43.dp),
                    ring = Color.Transparent,
                    fill = MemberColors[index % MemberColors.size],
                    initialsSize = 13.sp,
                )
                Text(member.nickname, Modifier.weight(1f).padding(start = 12.dp))
                if (member.id == detail?.ownerId) {
                    Text(
                        "ХОЗЯИН",
                        Modifier.background(Cream, CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        color = Ink,
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else if (isSelf) {
                    Text("ВЫ", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                if (!isSelf) {
                    ModerationMenu(
                        onReport = { moderation.openReport(ReportTarget.USER, member.id) },
                        onBlock = { moderation.toggleBlock(member.id) },
                        blocked = state.data.blockedUsers.any { it.id == member.id },
                    )
                }
            }
        }
    }
}

private val MemberColors =
    listOf(NightPanel, Color(0xFF55402E), Color(0xFF3F3C52), Color(0xFF503545), Color(0xFF304842))

@Composable
internal fun BonfireMembersEditor(
    state: AppState,
    detail: BonfireDetail,
    api: CampfireClient,
    onInvite: (String) -> Unit,
    onCancelInvitation: (Long) -> Unit,
    onRemoveMember: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val capacity = state.limits?.bonfireCapacity ?: 5
    var invitee by rememberSaveable { mutableStateOf("") }
    var kicking by remember { mutableStateOf<Long?>(null) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Участники", value = "${detail.membersCount} / $capacity")
        EditableMemberList(detail, api, state.busy, onKick = { kicking = it })
        Field(invitee, { invitee = it }, "Пригласить по псевдониму", error = state.fields["nickname"])
        val trimmedInvitee = invitee.trim()
        val inviteeLength = Character.codePointCount(trimmedInvitee, 0, trimmedInvitee.length)
        Primary(
            "Позвать к костру",
            enabled = !state.busy && inviteeLength >= 3 && detail.membersCount < capacity,
        ) {
            onInvite(invitee)
        }
        detail.invitations.orEmpty().forEach { invitation ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ждём ${invitation.user.nickname}", Modifier.weight(1f), color = Muted)
                TextButton(
                    onClick = { onCancelInvitation(invitation.user.id) },
                    enabled = !state.busy,
                ) {
                    Text("Отменить")
                }
            }
        }
        kicking?.let { id ->
            Confirm(
                "Удалить участника?",
                "Участник потеряет доступ к этому чату.",
                { kicking = null },
                {
                    kicking = null
                    onRemoveMember(id)
                },
            )
        }
    }
}

@Composable
private fun EditableMemberList(
    detail: BonfireDetail,
    api: CampfireClient,
    busy: Boolean,
    onKick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        detail.members.forEach { member ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    api,
                    member.nickname,
                    member.avatarUrl,
                    Modifier.size(40.dp),
                    ring = Color.Transparent,
                )
                Text(member.nickname, Modifier.weight(1f).padding(start = 10.dp))
                if (member.id == detail.ownerId) {
                    Text(
                        "ХОЗЯИН",
                        Modifier.background(Cream, CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        color = Ink,
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else {
                    TextButton(onClick = { onKick(member.id) }, enabled = !busy) {
                        Text("Удалить", color = ErrorColor)
                    }
                }
            }
        }
    }
}
