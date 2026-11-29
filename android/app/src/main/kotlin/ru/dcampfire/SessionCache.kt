package ru.dcampfire

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.atomic.AtomicReference
import ru.dcampfire.client.CampfireClient
import ru.dcampfire.data.SecureStore
import ru.dcampfire.data.StoredSession

private const val CACHED_MESSAGES_PER_BONFIRE = 1000

internal class SessionCache(context: Context, appState: MutableState<AppState>) {
    private val token = AtomicReference<String?>(null)
    val api = CampfireClient(BackendUrl.value, token::get)
    val storage = SecureStore(context, api.json)
    val signedIn: Boolean get() = token.get() != null

    private var state by appState

    @Volatile
    var generation = 0
        private set

    fun activate(accessToken: String) {
        token.set(accessToken)
    }

    fun invalidate() {
        generation++
        token.set(null)
    }

    suspend fun persist() {
        val currentToken = token.get() ?: return
        val epoch = generation
        val messages = state.data.messages.mapValues { it.value.takeLast(CACHED_MESSAGES_PER_BONFIRE) }
        val snapshot = state.data.copy(messages = messages)
        try {
            storage.save(StoredSession(currentToken, snapshot, state.onboarding)) {
                generation == epoch
            }
        } catch (_: IOException) {
            if (generation == epoch) state = state.copy(notice = "Не удалось сохранить данные на устройстве.")
        } catch (_: GeneralSecurityException) {
            if (generation == epoch) state = state.copy(notice = "Не удалось сохранить данные на устройстве.")
        }
    }
}
