package ru.dcampfire

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dcampfire.api.models.ChangePasswordRequest
import ru.dcampfire.api.models.DeleteAccountRequest
import ru.dcampfire.api.models.SetTopicsRequest
import ru.dcampfire.api.models.UpdateProfileRequest
import ru.dcampfire.client.CampfireClient
import ru.dcampfire.data.fieldText

private const val DEFAULT_AVATAR_LIMIT_BYTES = 5 * 1024 * 1024
private const val AVATAR_READ_BUFFER_SIZE = 8192

internal class ProfileActions(
    appState: MutableState<AppState>,
    private val resolver: ContentResolver,
    private val api: CampfireClient,
    private val actions: AppActions,
    private val sync: CampfireSync,
    private val session: CampfireSession,
) {
    private var state by appState

    fun setTopics(topics: List<Int>) = actions.run {
        val profile = api.body(api.profile.setTopics(SetTopicsRequest(topics)))
        state =
            state.copy(
                data = state.data.copy(profile = profile),
                screen = Screen.HOME,
                onboarding = false,
                notice = "Интересы сохранены.",
            )
        sync.synchronize()
    }

    fun updateNickname(nickname: String) = actions.run {
        val profile = api.body(api.profile.updateProfile(UpdateProfileRequest(nickname.trim())))
        state =
            state.copy(data = state.data.copy(profile = profile), notice = "Псевдоним сохранён.")
    }

    fun changePassword(current: String, new: String) = actions.run {
        api.done(api.profile.changePassword(ChangePasswordRequest(current, new)))
        state = state.copy(notice = "Пароль изменён.")
    }

    fun uploadAvatar(uri: Uri) = actions.run {
        val max = state.limits?.avatarMaxBytes ?: DEFAULT_AVATAR_LIMIT_BYTES
        val profile =
            withContext(Dispatchers.IO) {
                val bytes = readAvatar(uri, max) ?: return@withContext null
                api.uploadAvatar(bytes, resolver.getType(uri))
            }
        if (profile == null) {
            actions.validation(mapOf("file" to fieldText("file")))
        } else {
            state = state.copy(data = state.data.copy(profile = profile))
        }
    }

    fun deleteAvatar() = actions.run {
        api.done(api.profile.deleteAvatar())
        val profile = api.body(api.profile.getProfile())
        state = state.copy(data = state.data.copy(profile = profile))
    }

    fun deleteAccount(password: String) = actions.run {
        api.done(api.profile.deleteAccount(DeleteAccountRequest(password)))
        session.clear()
    }

    private fun readAvatar(uri: Uri, maxBytes: Int): ByteArray? = resolver.openInputStream(uri)?.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(AVATAR_READ_BUFFER_SIZE)
        var read: Int
        while (stream.read(buffer).also { read = it } != -1) {
            if (read > maxBytes - output.size()) return@use null
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    }
}
