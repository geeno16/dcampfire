package ru.dcampfire

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.dcampfire.client.CampfireClient

class CampfireViewModel(application: Application) : AndroidViewModel(application) {
    private val appState = mutableStateOf(AppState())
    var state by appState
        private set

    private val cache = SessionCache(application, appState)
    val api: CampfireClient get() = cache.api

    private val actions = AppActions(appState, viewModelScope, cache, ::logout, ::forgetBonfire)
    internal val chat = BonfireHistory(appState, cache, actions)
    private val sync = CampfireSync(appState, viewModelScope, cache, actions, chat)
    internal val moderation = ModerationActions(appState, api, actions, sync)
    private val realtime = RealtimeUpdates(appState, viewModelScope, cache, sync, chat, ::logout)
    internal val session = CampfireSession(appState, viewModelScope, cache, actions, sync, realtime)
    internal val bonfires = BonfireActions(appState, api, actions, sync, chat)
    internal val profile = ProfileActions(appState, application.contentResolver, api, actions, sync, session)

    init {
        viewModelScope.launch { session.restore() }
    }

    fun navigate(screen: Screen) {
        state = state.copy(screen = screen, error = null, notice = null, fields = emptyMap())
    }

    fun back() {
        when (state.screen) {
            Screen.REGISTER -> navigate(Screen.LOGIN)

            Screen.VERIFY -> navigate(Screen.REGISTER)

            Screen.PROFILE -> navigate(Screen.HOME)

            Screen.TOPICS -> {
                state = state.copy(onboarding = false)
                navigate(Screen.HOME)
                viewModelScope.launch { cache.persist() }
            }

            Screen.EDIT -> navigate(if (state.creating) Screen.HOME else Screen.CHAT)

            Screen.MEMBERS -> navigate(Screen.CHAT)

            Screen.CHAT -> {
                state = state.copy(selectedId = null)
                navigate(Screen.HOME)
                refresh()
            }

            else -> Unit
        }
    }

    fun dismissAnnouncement(message: String) {
        state = state.copy(
            error = state.error.takeUnless { it == message },
            notice = state.notice.takeUnless { it == message },
        )
    }

    fun refresh() = sync.refresh()

    fun validation(fields: Map<String, String>) = actions.validation(fields)

    private fun logout() {
        session.logout()
    }

    private fun forgetBonfire(id: Long) {
        chat.forgetBonfire(id)
    }
}
