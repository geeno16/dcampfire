package ru.dcampfire

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import ru.dcampfire.api.models.Problem
import ru.dcampfire.client.ApiFailure
import ru.dcampfire.client.InvalidResponse
import ru.dcampfire.data.PendingVerification
import ru.dcampfire.data.errorText
import ru.dcampfire.data.fieldText

internal class AppActions(
    appState: MutableState<AppState>,
    private val scope: CoroutineScope,
    private val cache: SessionCache,
    private val logout: () -> Unit,
    private val forgetBonfire: (Long) -> Unit,
) {
    private var state by appState
    private var actionJob: Job? = null
    private var actionRevision = 0
    private val storage = cache.storage
    private val api = cache.api

    fun run(block: suspend () -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true, error = null, notice = null, fields = emptyMap())
        val revision = actionRevision
        actionJob = scope.launch {
            try {
                execute {
                    block()
                    cache.persist()
                }
            } finally {
                if (revision == actionRevision) state = state.copy(busy = false)
            }
        }
    }

    fun validation(fields: Map<String, String>) {
        state = state.copy(fields = fields, error = fields.values.firstOrNull())
    }

    suspend fun execute(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: ApiFailure) {
            handleProblem(e.problem)
        } catch (_: InvalidResponse) {
            state = state.copy(error = "Сервер вернул неожиданный ответ. Обновите экран.")
        } catch (_: SerializationException) {
            state = state.copy(error = "Сервер вернул неожиданный ответ. Обновите экран.")
        } catch (_: IOException) {
            state = state.copy(offline = true, offlineFailureCount = state.offlineFailureCount + 1)
        }
    }

    private suspend fun handleProblem(problem: Problem) {
        val message = errorText(problem)
        val fields = validationFields(problem, message)
        when (problem.code) {
            "UNAUTHORIZED" -> {
                logout()
                return
            }

            "EMAIL_NOT_VERIFIED" -> {
                state = state.copy(screen = Screen.VERIFY)
                storage.savePending(PendingVerification(state.email))
            }

            "PAUSE_ACTIVE" -> {
                val seconds = problem.retryAfter ?: DEFAULT_MESSAGE_PAUSE_SECONDS
                val deadline =
                    problem.nextMessageAt?.let { api.localTimestamp(it.toInstant().toEpochMilli()) }
                        ?: (
                            System.currentTimeMillis() +
                                Duration.ofSeconds(seconds.toLong()).toMillis()
                            )
                state = state.copy(nextMessageAt = maxOf(state.nextMessageAt, deadline))
            }

            "RESEND_TOO_EARLY" -> {
                state = state.copy(resendAt = state.resendDeadline(problem.retryAfter))
                storage.savePending(PendingVerification(state.email, state.resendAt))
            }

            "BONFIRE_NOT_FOUND" -> state.selectedId?.let(forgetBonfire)
        }
        val validationMessage =
            fields.values.firstOrNull().takeIf { problem.code == "VALIDATION_FAILED" }
        state = state.copy(error = validationMessage ?: message, fields = fields, offline = false)
    }

    private fun validationFields(problem: Problem, message: String): Map<String, String> = buildMap {
        problem.errors.orEmpty().forEach {
            val field = it.field.removePrefix("query.").substringBefore('.')
            put(field, fieldText(field))
        }
        when (problem.code) {
            "NICKNAME_TAKEN" -> put("nickname", message)
            "EMAIL_TAKEN" -> put("email", message)
            "ALBUM_NOT_FOUND", "ALBUM_LOOKUP_FAILED" -> put("album_url", message)
            "TOPIC_NOT_FOUND" -> if (state.screen == Screen.EDIT) put("topic_ids", message)
        }
    }

    fun cancel() {
        actionRevision++
        actionJob?.cancel()
        actionJob = null
    }
}

private const val DEFAULT_RESEND_COOLDOWN_SECONDS = 60

internal fun AppState.resendDeadline(seconds: Int? = null): Long {
    val delay = seconds ?: limits?.emailCodeResendCooldownSeconds ?: DEFAULT_RESEND_COOLDOWN_SECONDS
    return System.currentTimeMillis() + Duration.ofSeconds(delay.toLong()).toMillis()
}
