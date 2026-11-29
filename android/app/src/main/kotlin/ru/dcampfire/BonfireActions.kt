package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import ru.dcampfire.api.models.BonfireCreateRequest
import ru.dcampfire.api.models.InviteRequest
import ru.dcampfire.client.CampfireClient

internal class BonfireActions(
    appState: MutableState<AppState>,
    private val api: CampfireClient,
    private val actions: AppActions,
    private val sync: CampfireSync,
    private val history: BonfireHistory,
) {
    private var state by appState

    fun openBonfire(id: Long) {
        if (state.busy) return
        state =
            state.copy(
                selectedId = id,
                screen = Screen.CHAT,
                error = null,
                creating = false,
            )
        actions.run { history.loadBonfire(id) }
    }

    fun join(id: Long) = actions.run {
        val detail = api.body(api.membership.joinBonfire(id))
        state =
            state.copy(
                data = state.data.copy(details = state.data.details + (id to detail)),
                selectedId = id,
                screen = Screen.CHAT,
                creating = false,
            )
        sync.synchronize()
    }

    fun decline(id: Long) = actions.run {
        api.done(api.membership.declineInvitation(id))
        sync.synchronize()
    }

    fun editBonfire(create: Boolean) {
        state =
            state.copy(
                creating = create,
                selectedId = if (create) null else state.selectedId,
                albumPreview = if (create) null else state.selected?.album?.title,
                screen = Screen.EDIT,
                fields = emptyMap(),
                error = null,
            )
    }

    fun lookupAlbum(url: String) = actions.run {
        state = state.copy(albumPreview = null)
        state = state.copy(albumPreview = api.body(api.albums.lookupAlbum(url.trim())).title)
    }

    fun saveBonfire(name: String, color: String, topics: List<Int>, url: String, isOpen: Boolean) = actions.run {
        val draft =
            BonfireCreateRequest(
                name.trim(),
                color,
                topics,
                url.trim().takeIf(String::isNotEmpty),
                isOpen,
            )
        val response =
            if (state.creating) {
                api.bonfires.createBonfire(draft)
            } else {
                api.bonfires.updateBonfire(
                    requireNotNull(state.selectedId),
                    api.json.encodeToJsonElement(draft).jsonObject,
                )
            }
        val detail = api.body(response)
        state =
            state.copy(
                data = state.data.copy(details = state.data.details + (detail.id to detail)),
                selectedId = detail.id,
                creating = false,
                screen = Screen.CHAT,
            )
        sync.synchronize()
    }

    fun deleteBonfire() = actions.run {
        api.done(api.bonfires.deleteBonfire(requireNotNull(state.selectedId)))
        state = state.copy(screen = Screen.HOME, selectedId = null)
        sync.synchronize()
    }

    fun removeMember(id: Long) = actions.run {
        api.done(api.membership.removeMember(requireNotNull(state.selectedId), id))
        if (id == state.data.profile?.id) {
            state = state.copy(screen = Screen.HOME, selectedId = null)
        }
        sync.synchronize()
    }

    fun invite(nickname: String) = actions.run {
        val id = requireNotNull(state.selectedId)
        api.done(api.membership.invite(id, InviteRequest(nickname.trim())))
        history.loadBonfire(id)
        state = state.copy(notice = "Приглашение отправлено.")
    }

    fun cancelInvitation(userId: Long) = actions.run {
        val id = requireNotNull(state.selectedId)
        api.done(api.membership.cancelInvitation(id, userId))
        history.loadBonfire(id)
    }
}
