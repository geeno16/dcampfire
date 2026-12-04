package ru.dcampfire.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.dcampfire.AppState
import ru.dcampfire.api.models.ProfileRead
import ru.dcampfire.client.CampfireClient

@Composable
internal fun ProfileScreen(
    state: AppState,
    api: CampfireClient,
    onBack: () -> Unit,
    onUploadAvatar: (Uri) -> Unit,
    onDeleteAvatar: () -> Unit,
    onUpdateNickname: (String) -> Unit,
    onChangePassword: (String, String) -> Unit,
    onValidation: (Map<String, String>) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    onUnblock: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = state.data.profile
    Page("Профиль", modifier, onBack = onBack) {
        ProfileAvatar(state, profile, api, onUploadAvatar, onDeleteAvatar)
        ProfileIdentity(state, profile, onUpdateNickname, onValidation)
        ProfilePassword(state, onChangePassword, onValidation)
        BlockedUsers(state.data.blockedUsers, api, !state.busy, onUnblock)
        LegalLinks(showSupport = true)
        AccountControls(state, onLogout, onDeleteAccount, Modifier.padding(top = 36.dp))
    }
}

@Composable
private fun ProfileAvatar(
    state: AppState,
    profile: ProfileRead?,
    api: CampfireClient,
    onUploadAvatar: (Uri) -> Unit,
    onDeleteAvatar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let(onUploadAvatar)
        }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(
            api,
            profile?.nickname.orEmpty(),
            profile?.avatarUrl,
            Modifier.size(122.dp).align(Alignment.CenterHorizontally),
            initialsSize = 35.sp,
        )
        Row(
            Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionPill("Изменить фото", { picker.launch("image/*") }, enabled = !state.busy)
            if (profile?.avatarUrl != null) {
                ActionPill(
                    "Удалить",
                    onClick = onDeleteAvatar,
                    enabled = !state.busy,
                    containerColor = NightPanel,
                    contentColor = Cream,
                )
            }
        }
        Text(
            "JPEG или PNG до 5 МБ",
            Modifier.align(Alignment.CenterHorizontally),
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
        state.fields["file"]?.let { Text(it, color = ErrorColor) }
    }
}

@Composable
private fun ProfileIdentity(
    state: AppState,
    profile: ProfileRead?,
    onUpdateNickname: (String) -> Unit,
    onValidation: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nickname by rememberSaveable(profile?.id) { mutableStateOf(profile?.nickname.orEmpty()) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(
            nickname,
            { nickname = it },
            "Псевдоним",
            error = state.fields["nickname"],
            action = {
                if (nickname.trim() != profile?.nickname) {
                    TextButton(
                        enabled = !state.busy,
                        onClick = {
                            val min = state.limits?.nicknameMinLength ?: 3
                            val max = state.limits?.nicknameMaxLength ?: 20
                            val trimmedNickname = nickname.trim()
                            val length =
                                Character.codePointCount(trimmedNickname, 0, trimmedNickname.length)
                            if (length in min..max) {
                                onUpdateNickname(nickname)
                            } else {
                                onValidation(
                                    mapOf("nickname" to "Псевдоним: от $min до $max символов."),
                                )
                            }
                        },
                    ) {
                        Text("Сохранить")
                    }
                }
            },
        )
        Column(
            Modifier.fillMaxWidth()
                .background(Panel.copy(alpha = .62f), RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 11.dp),
        ) {
            Text(
                "Адрес почты · не меняется",
                color = Muted,
                style = MaterialTheme.typography.labelSmall,
            )
            Text(profile?.email.orEmpty(), color = Muted)
        }
    }
}

@Composable
private fun ProfilePassword(
    state: AppState,
    onChangePassword: (String, String) -> Unit,
    onValidation: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    LaunchedEffect(state.notice) {
        if (state.notice == "Пароль изменён.") {
            current = ""
            new = ""
        }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Пароль")
        Field(current, { current = it }, "Текущий пароль", password = true)
        Field(
            new,
            { new = it },
            "Новый пароль",
            error = state.fields["new_password"],
            password = true,
            action = {
                TextButton(
                    enabled = !state.busy && current.isNotEmpty(),
                    onClick = {
                        val min = state.limits?.passwordMinLength ?: 8
                        if (Character.codePointCount(new, 0, new.length) in min..128) {
                            onChangePassword(current, new)
                        } else {
                            onValidation(
                                mapOf("new_password" to "Пароль: от $min до 128 символов."),
                            )
                        }
                    },
                ) {
                    Text("Сменить")
                }
            },
        )
    }
}

@Composable
private fun AccountControls(
    state: AppState,
    onLogout: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var logout by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionPill("Выйти из аккаунта", { logout = true }, Modifier.fillMaxWidth(), !state.busy, Panel, Cream)
        ActionPill(
            "Удалить аккаунт",
            { delete = true },
            Modifier.fillMaxWidth(),
            !state.busy,
            Color(0xFF392520),
            ErrorColor,
        )
        if (logout) {
            Confirm(
                "Выйти из аккаунта?",
                "Сохранённые на устройстве данные будут очищены.",
                { logout = false },
                {
                    logout = false
                    onLogout()
                },
            )
        }
        if (delete) {
            DeleteAccountDialog(state.busy, state.error, onDismiss = {
                delete = false
            }, onDeleteAccount = onDeleteAccount)
        }
    }
}

@Composable
private fun DeleteAccountDialog(
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var deletePassword by remember { mutableStateOf("") }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = {
            if (!busy) onDismiss()
        },
        title = { Text("Удалить аккаунт?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Ваши костры будут удалены. В чужих чатах сообщения останутся без имени автора. " +
                        "Действие нельзя отменить.",
                )
                Field(
                    deletePassword,
                    { deletePassword = it },
                    "Пароль для подтверждения",
                    password = true,
                )
                error?.let { Text(it, color = ErrorColor) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onDeleteAccount(deletePassword) },
                enabled = deletePassword.isNotEmpty() && !busy,
            ) {
                Text("Удалить", color = ErrorColor)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
            ) {
                Text("Отмена")
            }
        },
    )
}
