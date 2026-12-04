package ru.dcampfire.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ru.dcampfire.BackendUrl
import ru.dcampfire.ReportSubject
import ru.dcampfire.api.models.UserBrief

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
    Column(modifier) {
        TextButton(onClick = { uriHandler.openUri("$root/rules") }) { Text("Правила общения") }
        TextButton(onClick = { uriHandler.openUri("$root/privacy") }) { Text("Политика конфиденциальности") }
        if (showSupport) {
            TextButton(onClick = { runCatching { uriHandler.openUri("mailto:send.zpko@gmail.com") } }) {
                Text("Поддержка: send.zpko@gmail.com")
            }
        }
    }
}

@Composable
internal fun BlockedUsers(users: List<UserBrief>, onUnblock: (Long) -> Unit, modifier: Modifier = Modifier) {
    if (users.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        Text("Заблокированные пользователи")
        users.forEach { user ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(user.nickname, Modifier.weight(1f))
                TextButton(onClick = { onUnblock(user.id) }) { Text("Разблокировать") }
            }
        }
    }
}
