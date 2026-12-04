package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import ru.dcampfire.api.models.ModerationState

private const val RECOMMENDED_BONFIRES_PAGE_SIZE = 50

internal class CampfireSync(
    appState: MutableState<AppState>,
    private val scope: CoroutineScope,
    private val cache: SessionCache,
    private val actions: AppActions,
    private val history: BonfireHistory,
) {
    private var state by appState
    private val api = cache.api
    private val syncLock = Mutex()
    private var refreshJob: Job? = null
    private var refreshAgain = false

    fun refresh() {
        if (state.screen == Screen.LOADING) return
        if (refreshJob?.isActive == true) {
            refreshAgain = true
            return
        }
        val epoch = cache.generation
        refreshJob = scope.launch {
            state = state.copy(refreshing = true)
            try {
                actions.execute {
                    do {
                        refreshAgain = false
                        if (cache.signedIn) synchronize() else loadPublicConfig()
                    } while (refreshAgain)
                }
            } finally {
                if (cache.generation == epoch) state = state.copy(refreshing = false)
            }
        }
    }

    fun stop() {
        refreshJob?.cancel()
        refreshJob = null
        refreshAgain = false
        state = state.copy(refreshing = false)
    }

    suspend fun loadPublicConfig() {
        val config = api.body(api.reference.getConfig())
        state = state.copy(data = state.data.copy(config = config), offline = false)
    }

    private fun applyModeration(moderation: ModerationState) {
        val updated = state.data.withModeration(moderation)
        state = state.copy(data = updated, exhaustedHistory = state.exhaustedHistory.intersect(updated.messages.keys))
    }

    suspend fun synchronize() = syncLock.withLock {
        coroutineScope {
            val configTask = async { api.body(api.reference.getConfig()) }
            val profileTask = async { api.body(api.profile.getProfile()) }
            val topicsTask = async { api.body(api.reference.listTopics()) }
            val mineTask = async { api.body(api.bonfires.listMyBonfires()) }
            val recommendationsTask = async {
                try {
                    api.body(api.bonfires.listRecommended(limit = RECOMMENDED_BONFIRES_PAGE_SIZE))
                } catch (_: IOException) {
                    null
                } catch (_: SerializationException) {
                    null
                }
            }
            val invitationsTask = async { api.body(api.membership.listInvitations()) }
            val moderationTask = async { api.body(api.moderation.getModerationState()) }
            val config = configTask.await()
            val profile = profileTask.await()
            val topics = topicsTask.await()
            val mine = mineTask.await()
            val invitations = invitationsTask.await()
            val ids = mine.map { it.id }.toSet()
            state =
                state.copy(
                    data =
                        state.data.copy(
                            config = config,
                            profile = profile,
                            topics = topics,
                            mine = mine,
                            invitations = invitations,
                            details = state.data.details.filterKeys { it in ids },
                            messages = state.data.messages.filterKeys { it in ids },
                            cursors = state.data.cursors.filterKeys { it in ids },
                        ),
                    exhaustedHistory = state.exhaustedHistory.intersect(ids),
                    offline = false,
                )
            applyModeration(moderationTask.await())
            refreshSelectedBonfire(ids)
            cache.persist()
            val recommendations = recommendationsTask.await()
            val recommendationsChanged =
                recommendations != null && recommendations != state.data.recommended
            state =
                state.copy(
                    data = state.data.copy(recommended = recommendations ?: state.data.recommended),
                    recommendationsUnavailable = recommendations == null,
                )
            if (recommendationsChanged) cache.persist()
        }
    }

    private suspend fun refreshSelectedBonfire(available: Set<Long>) {
        val id = state.selectedId ?: return
        if (id in available) {
            history.loadBonfire(id)
        } else if (state.screen in setOf(Screen.CHAT, Screen.MEMBERS, Screen.EDIT)) {
            state =
                state.copy(
                    screen = Screen.HOME,
                    selectedId = null,
                    notice = "Этот костёр больше недоступен.",
                )
        }
    }
}
