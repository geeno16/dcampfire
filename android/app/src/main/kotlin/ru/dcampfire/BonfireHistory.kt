package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import ru.dcampfire.api.models.MessageRead
import ru.dcampfire.api.models.SendMessageRequest

private const val OLDER_MESSAGES_PAGE_SIZE = 50
private const val CATCH_UP_PAGE_SIZE = 100
internal const val DEFAULT_MESSAGE_PAUSE_SECONDS = 10

internal class BonfireHistory(
    appState: MutableState<AppState>,
    private val cache: SessionCache,
    private val actions: AppActions,
) {
    private var state by appState
    private val api = cache.api
    private val historyLock = Mutex()

    suspend fun loadBonfire(id: Long) = historyLock.withLock {
        val epoch = cache.generation
        val detail = api.body(api.bonfires.getBonfire(id))
        val messages = mutableListOf<MessageRead>()
        var cursor = state.data.cursors[id] ?: 0
        val initial = cursor == 0L
        if (initial) {
            messages += api.body(api.messages.listMessages(id, limit = OLDER_MESSAGES_PAGE_SIZE))
            cursor = messages.lastOrNull()?.id ?: 0
        } else {
            do {
                val page =
                    api.body(
                        api.messages.listMessages(id, afterId = cursor, limit = CATCH_UP_PAGE_SIZE),
                    )
                messages += page
                cursor = page.lastOrNull()?.id ?: cursor
            } while (page.size == CATCH_UP_PAGE_SIZE)
        }
        if (cache.generation != epoch || !hasBonfire(id)) return@withLock
        state =
            state.copy(
                data =
                    state.data
                        .withMessages(id, messages)
                        .copy(
                            details = state.data.details + (id to detail),
                            cursors = state.data.cursors + (id to cursor),
                        ),
                exhaustedHistory =
                    if (initial && messages.size < OLDER_MESSAGES_PAGE_SIZE) {
                        state.exhaustedHistory + id
                    } else {
                        state.exhaustedHistory
                    },
                offline = false,
                nextMessageAt =
                    maxOf(
                        state.nextMessageAt,
                        detail.nextMessageAt?.let {
                            api.localTimestamp(it.toInstant().toEpochMilli())
                        } ?: 0,
                    ),
            )
    }

    suspend fun loadOlder(id: Long, beforeId: Long) = historyLock.withLock {
        if (state.selectedId != id || !state.canLoadOlder || state.messages.firstOrNull()?.id != beforeId) {
            return@withLock
        }
        actions.execute {
            val epoch = cache.generation
            val page = api.body(api.messages.listMessages(id, beforeId = beforeId, limit = OLDER_MESSAGES_PAGE_SIZE))
            if (cache.generation != epoch || state.selectedId != id || !hasBonfire(id)) return@execute
            state = state.copy(
                data = state.data.withMessages(id, page),
                exhaustedHistory = if (page.size < OLDER_MESSAGES_PAGE_SIZE) {
                    state.exhaustedHistory + id
                } else {
                    state.exhaustedHistory
                },
            )
            cache.persist()
        }
    }

    fun sendMessage(body: String) = actions.run {
        val id = state.selectedId ?: return@run
        val sent = api.body(api.messages.sendMessage(id, SendMessageRequest(body.trim())))
        state =
            state.copy(
                data =
                    if (hasBonfire(id)) {
                        state.data.withMessages(id, listOf(sent.message))
                    } else {
                        state.data
                    },
                nextMessageAt =
                    maxOf(
                        state.nextMessageAt,
                        api.localTimestamp(sent.nextMessageAt.toInstant().toEpochMilli()),
                    ),
                sentRevision =
                    if (state.selectedId == id) state.sentRevision + 1 else state.sentRevision,
                offline = false,
            )
    }

    suspend fun applyMessageEvent(id: Long, frame: JsonElement) {
        if (!hasBonfire(id)) return
        val message = runCatching { api.json.decodeFromJsonElement<MessageRead>(frame) }.getOrNull()
        if (message != null) {
            state = state.copy(data = state.data.withMessages(id, listOf(message)))
            if (message.author?.id?.let { it == state.data.profile?.id } == true) {
                val seconds = state.limits?.messagePauseSeconds ?: DEFAULT_MESSAGE_PAUSE_SECONDS
                val deadline = message.createdAt.plusSeconds(seconds.toLong())
                val nextMessageAt = api.localTimestamp(deadline.toInstant().toEpochMilli())
                state = state.copy(nextMessageAt = maxOf(state.nextMessageAt, nextMessageAt))
            }
            cache.persist()
        }
    }

    private fun hasBonfire(id: Long): Boolean = id in state.data.details || state.data.mine.any { it.id == id }

    fun forgetBonfire(id: Long) {
        val wasSelected = state.selectedId == id
        state =
            state.copy(
                data =
                    state.data.copy(
                        details = state.data.details - id,
                        messages = state.data.messages - id,
                        cursors = state.data.cursors - id,
                        mine = state.data.mine.filterNot { it.id == id },
                    ),
                selectedId = if (wasSelected) null else state.selectedId,
                screen = if (wasSelected) Screen.HOME else state.screen,
                exhaustedHistory = state.exhaustedHistory - id,
            )
    }
}
