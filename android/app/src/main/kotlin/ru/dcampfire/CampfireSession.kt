package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ru.dcampfire.api.models.AuthResponse
import ru.dcampfire.api.models.LoginRequest
import ru.dcampfire.api.models.RegisterRequest
import ru.dcampfire.api.models.ResendCodeRequest
import ru.dcampfire.api.models.VerifyEmailRequest
import ru.dcampfire.data.LocalSnapshot
import ru.dcampfire.data.PendingVerification

internal class CampfireSession(
    appState: MutableState<AppState>,
    private val scope: CoroutineScope,
    private val cache: SessionCache,
    private val actions: AppActions,
    private val sync: CampfireSync,
    private val realtime: RealtimeUpdates,
) {
    private var state by appState
    private val api = cache.api
    private val storage = cache.storage

    suspend fun restore() {
        val saved = storage.session()
        if (saved != null && saved.snapshot.profile != null) {
            cache.activate(saved.token)
            state =
                state.copy(
                    data = saved.snapshot,
                    screen = if (saved.onboarding) Screen.TOPICS else Screen.HOME,
                    onboarding = saved.onboarding,
                )
            realtime.connect()
            sync.refresh()
        } else {
            val pending = storage.pending()
            state =
                state.copy(
                    email = pending?.email.orEmpty(),
                    resendAt = pending?.resendAt ?: 0,
                    screen = if (pending == null) Screen.REGISTER else Screen.VERIFY,
                )
            actions.execute { sync.loadPublicConfig() }
        }
    }

    fun register(nickname: String, email: String, password: String) = actions.run {
        val response =
            api.body(
                api.auth.register(RegisterRequest(nickname.trim(), email.trim(), password, true)),
            )
        state =
            state.copy(
                email = response.email,
                screen = Screen.VERIFY,
                offline = false,
                resendAt = state.resendDeadline(),
            )
        storage.savePending(PendingVerification(response.email, state.resendAt))
    }

    fun verify(code: String) = actions.run {
        establish(api.body(api.auth.verifyEmail(VerifyEmailRequest(state.email, code))), true)
    }

    fun resend() = actions.run {
        api.done(api.auth.resendCode(ResendCodeRequest(state.email)))
        state =
            state.copy(
                resendAt = state.resendDeadline(),
                notice = "Новый код отправлен.",
            )
        storage.savePending(PendingVerification(state.email, state.resendAt))
    }

    fun login(email: String, password: String) = actions.run {
        state = state.copy(email = email.trim())
        establish(api.body(api.auth.login(LoginRequest(email.trim(), password))), false)
    }

    private suspend fun establish(response: AuthResponse, onboarding: Boolean) {
        cache.invalidate()
        realtime.stop()
        sync.stop()
        storage.clear()
        cache.activate(response.accessToken)
        state =
            state.copy(
                data = LocalSnapshot(profile = response.profile, config = state.data.config),
                screen = if (onboarding) Screen.TOPICS else Screen.HOME,
                onboarding = onboarding,
                selectedId = null,
                offline = false,
                nextMessageAt = 0,
            )
        cache.persist()
        realtime.connect()
        sync.refresh()
    }

    fun logout() {
        actions.cancel()
        scope.launch { clear() }
    }

    suspend fun clear() {
        cache.invalidate()
        realtime.stop()
        sync.stop()
        state = AppState(data = LocalSnapshot(config = state.data.config), screen = Screen.LOGIN)
        storage.clear()
    }
}
