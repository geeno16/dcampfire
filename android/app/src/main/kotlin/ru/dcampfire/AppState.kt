package ru.dcampfire

import ru.dcampfire.api.models.BonfireDetail
import ru.dcampfire.api.models.LimitsRead
import ru.dcampfire.api.models.MessageRead
import ru.dcampfire.data.LocalSnapshot

enum class Screen {
    LOADING,
    LOGIN,
    REGISTER,
    VERIFY,
    TOPICS,
    HOME,
    CHAT,
    MEMBERS,
    EDIT,
    PROFILE,
}

data class AppState(
    val data: LocalSnapshot = LocalSnapshot(),
    val screen: Screen = Screen.LOADING,
    val onboarding: Boolean = false,
    val selectedId: Long? = null,
    val creating: Boolean = true,
    val busy: Boolean = false,
    val refreshing: Boolean = false,
    val offline: Boolean = false,
    val offlineFailureCount: Int = 0,
    val recommendationsUnavailable: Boolean = false,
    val realtimeConnected: Boolean = false,
    val email: String = "",
    val resendAt: Long = 0,
    val nextMessageAt: Long = 0,
    val error: String? = null,
    val notice: String? = null,
    val fields: Map<String, String> = emptyMap(),
    val albumPreview: String? = null,
    val exhaustedHistory: Set<Long> = emptySet(),
    val sentRevision: Int = 0,
    val reporting: ReportSubject? = null,
) {
    val selected: BonfireDetail?
        get() = data.details[selectedId]

    val messages: List<MessageRead>
        get() = data.messages[selectedId].orEmpty()

    val canLoadOlder: Boolean
        get() = selectedId != null && selectedId !in exhaustedHistory

    val limits: LimitsRead?
        get() = data.config?.limits
}
