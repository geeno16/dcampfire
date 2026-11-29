package ru.dcampfire

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import ru.dcampfire.ui.Cream
import ru.dcampfire.ui.ErrorColor
import ru.dcampfire.ui.Panel
import ru.dcampfire.ui.hasBonfireFieldError

@Composable
internal fun AppFeedback(
    state: AppState,
    hostState: SnackbarHostState,
    onRetry: () -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val retry by rememberUpdatedState(onRetry)
    val dismiss by rememberUpdatedState(onDismiss)
    val error = state.error?.takeUnless { state.screen == Screen.EDIT && hasBonfireFieldError(state.fields, it) }
    val announcement = (error ?: state.notice)?.let { Announcement(it, isError = error != null) }
    LaunchedEffect(hostState, announcement) {
        if (announcement != null) {
            hostState.showSnackbar(announcement)
            dismiss(announcement.message)
        }
    }

    val offlineMessage = if (state.data.profile == null) {
        "Нет связи с сервером."
    } else {
        "Нет связи. Показаны сохранённые данные."
    }
    LaunchedEffect(hostState, state.offline, state.offlineFailureCount) {
        if (state.offline) {
            val result = hostState.showSnackbar(offlineMessage, "Повторить", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) retry()
        }
    }

    val reconnecting = state.screen == Screen.CHAT && !state.realtimeConnected && !state.offline
    LaunchedEffect(hostState, reconnecting) {
        if (reconnecting) hostState.showSnackbar("Переподключаемся к чату…")
    }

    SnackbarHost(hostState, modifier) { data ->
        val isError = (data.visuals as? Announcement)?.isError == true
        Snackbar(data, containerColor = Panel, contentColor = if (isError) ErrorColor else Cream)
    }
}

private data class Announcement(override val message: String, val isError: Boolean) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Short
}
