package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import ru.dcampfire.api.models.ReportRequest
import ru.dcampfire.api.models.ReportTarget
import ru.dcampfire.client.CampfireClient

data class ReportSubject(val target: ReportTarget, val id: Long)

internal class ModerationActions(
    appState: MutableState<AppState>,
    private val api: CampfireClient,
    private val actions: AppActions,
    private val sync: CampfireSync,
) {
    private var state by appState

    fun openReport(target: ReportTarget, id: Long) {
        if (!state.busy) state = state.copy(reporting = ReportSubject(target, id))
    }

    fun closeReport() {
        if (!state.busy) state = state.copy(reporting = null)
    }

    fun submitReport(reason: String) = actions.run {
        val subject = state.reporting ?: return@run
        api.done(api.moderation.submitReport(ReportRequest(subject.target, subject.id, reason.trim())))
        state = state.copy(reporting = null, notice = "Жалоба отправлена.")
    }

    fun toggleBlock(userId: Long) = actions.run {
        val blocked = state.data.blockedUsers.any { it.id == userId }
        val response = if (blocked) api.moderation.unblockUser(userId) else api.moderation.blockUser(userId)
        api.done(response)
        sync.synchronize()
        state = state.copy(notice = if (blocked) "Пользователь разблокирован." else "Пользователь заблокирован.")
    }
}
