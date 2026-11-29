package ru.dcampfire.client

import java.io.IOException
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

private const val ACCOUNT_DELETED_CLOSE_CODE = 4401
private const val POLICY_VIOLATION_CLOSE_CODE = 1008
private const val INITIAL_RECONNECT_DELAY_MS = 1_000L
private const val MAX_RECONNECT_DELAY_MS = 30_000L

@Serializable data class ServerEvent(val type: String, val data: JsonObject)

sealed interface RealtimeSignal {
    data object Connected : RealtimeSignal

    data object Disconnected : RealtimeSignal

    data object SignedOut : RealtimeSignal

    data class Event(val value: ServerEvent) : RealtimeSignal
}

class RealtimeClient(private val api: CampfireClient) {
    private fun connection(): Flow<RealtimeSignal> = callbackFlow {
        val socket =
            api.http.newWebSocket(
                api.websocketRequest(),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        trySend(RealtimeSignal.Connected)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val event = runCatching {
                            api.json.decodeFromString<ServerEvent>(text)
                        }
                            .getOrNull()
                        if (event != null && trySend(RealtimeSignal.Event(event)).isFailure) {
                            close(IOException("Event buffer full"))
                            webSocket.cancel()
                        }
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(code, reason)
                        if (code == ACCOUNT_DELETED_CLOSE_CODE || code == POLICY_VIOLATION_CLOSE_CODE) {
                            trySend(RealtimeSignal.SignedOut)
                        }
                        close()
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        close()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (response?.code == HTTP_UNAUTHORIZED || response?.code == HTTP_FORBIDDEN) {
                            trySend(RealtimeSignal.SignedOut)
                            close()
                        } else {
                            close(t)
                        }
                    }
                },
            )
        awaitClose { socket.cancel() }
    }

    fun events(): Flow<RealtimeSignal> = flow {
        var delayMs = INITIAL_RECONNECT_DELAY_MS
        var signedOut = false
        while (!signedOut) {
            connection()
                .catch { if (it is CancellationException) throw it }
                .collect { signal ->
                    if (signal == RealtimeSignal.Connected) delayMs = INITIAL_RECONNECT_DELAY_MS
                    if (signal == RealtimeSignal.SignedOut) signedOut = true
                    emit(signal)
                }
            if (!signedOut) {
                emit(RealtimeSignal.Disconnected)
                delay(delayMs)
                delayMs = (delayMs * 2).coerceAtMost(MAX_RECONNECT_DELAY_MS)
            }
        }
    }
}
