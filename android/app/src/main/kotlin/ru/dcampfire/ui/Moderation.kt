package ru.dcampfire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dcampfire.BackendUrl
import ru.dcampfire.ReportSubject
import ru.dcampfire.api.models.UserBrief
import ru.dcampfire.client.CampfireClient

private const val REPORT_REASON_LIMIT = 250

@Composable
internal fun ModerationMenu(
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
    onBlock: (() -> Unit)? = null,
    blocked: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Действия модерации" },
        ) {
            Text("⋮", color = Cream)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Пожаловаться") },
                onClick = {
                    expanded = false
                    onReport()
                },
            )
            if (onBlock != null) {
                DropdownMenuItem(
                    text = { Text(if (blocked) "Разблокировать" else "Заблокировать") },
                    onClick = {
                        expanded = false
                        onBlock()
                    },
                )
            }
        }
    }
}

@Composable
internal fun ReportDialog(
    subject: ReportSubject,
    sending: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var reason by rememberSaveable(subject.target, subject.id) { mutableStateOf("") }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text("Пожаловаться") },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(REPORT_REASON_LIMIT) },
                label = { Text("Причина жалобы") },
                enabled = !sending,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(reason) }, enabled = !sending && reason.isNotBlank()) {
                Text("Отправить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !sending) { Text("Отмена") }
        },
    )
}

@Composable
internal fun LegalLinks(modifier: Modifier = Modifier, showSupport: Boolean = false) {
    val uriHandler = LocalUriHandler.current
    val root = BackendUrl.value.trimEnd('/')
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(if (showSupport) "Документы и поддержка" else "Документы")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel)) {
            DocumentRow("Правила общения", { uriHandler.openUri("$root/rules") })
            DocumentDivider()
            DocumentRow("Политика конфиденциальности", { uriHandler.openUri("$root/privacy") })
            if (showSupport) {
                DocumentDivider()
                DocumentRow(
                    "Написать в поддержку",
                    { runCatching { uriHandler.openUri("mailto:send.zpko@gmail.com") } },
                    detail = "send.zpko@gmail.com",
                )
            }
        }
    }
}

@Composable
private fun DocumentRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = Cream, style = MaterialTheme.typography.titleSmall)
            detail?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodySmall) }
        }
        Text("↗", Modifier.clearAndSetSemantics {}, color = Orange, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DocumentDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(horizontal = 16.dp), color = Cream.copy(alpha = .14f))
}

@Composable
internal fun BlockedUsers(
    users: List<UserBrief>,
    api: CampfireClient,
    enabled: Boolean,
    onUnblock: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Заблокированные участники", value = users.size.toString())
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (users.isEmpty()) {
                Text("Список пуст", Modifier.padding(4.dp), color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
            users.forEach { user ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(api, user.nickname, user.avatarUrl, Modifier.size(40.dp), ring = Color.Transparent)
                    Text(user.nickname, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ActionPill(
                        "Разблокировать",
                        { onUnblock(user.id) },
                        enabled = enabled,
                        containerColor = NightPanel,
                        contentColor = Cream,
                    )
                }
            }
        }
    }
}
