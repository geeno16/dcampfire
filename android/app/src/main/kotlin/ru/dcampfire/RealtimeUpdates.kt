package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import ru.dcampfire.client.RealtimeClient
import ru.dcampfire.client.RealtimeSignal
import ru.dcampfire.client.ServerEvent

internal class RealtimeUpdates(
    appState: MutableState<AppState>,
    private val scope: CoroutineScope,
    private val cache: SessionCache,
    private val sync: CampfireSync,
    private val history: BonfireHistory,
    private val logout: () -> Unit,
) {
    private var state by appState
    private var job: Job? = null

    fun connect() {
        stop()
        job = scope.launch {
            RealtimeClient(cache.api).events().collect { signal ->
                when (signal) {
                    RealtimeSignal.Connected -> {
                        state = state.copy(realtimeConnected = true)
                        sync.refresh()
                    }

                    RealtimeSignal.Disconnected -> state = state.copy(realtimeConnected = false)

                    RealtimeSignal.SignedOut -> logout()

                    is RealtimeSignal.Event -> applyEvent(signal.value)
                }
            }
        }
    }

    private suspend fun applyEvent(event: ServerEvent) {
        if (event.type == "moderation.updated") {
            sync.refresh()
            return
        }
        val id = (event.data["bonfire_id"] as? JsonPrimitive)?.longOrNull ?: return
        when (event.type) {
            "message.created" -> event.data["message"]?.let { history.applyMessageEvent(id, it) }

            "bonfire.removed" -> {
                history.forgetBonfire(id)
                state = state.copy(notice = "Состав ваших костров изменился.")
                sync.refresh()
                cache.persist()
            }

            "bonfire.updated",
            "invitation.created",
            "invitation.removed",
            -> sync.refresh()
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        state = state.copy(realtimeConnected = false)
    }
}
