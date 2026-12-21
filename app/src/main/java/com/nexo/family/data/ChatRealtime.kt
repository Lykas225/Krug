package com.nexo.family.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/**
 * Подписка на изменения сообщений одного чата через Supabase Realtime.
 * Сам текст не читает: при любом изменении просто сообщает, что пора обновить чат.
 */
class ChatRealtime(
    private val config: ServerConfig,
    private val chatId: String,
    private val tokenProvider: () -> String?,
    private val onChange: () -> Unit
) {
    @Volatile
    var connected: Boolean = false
        private set

    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()

    private fun joinMessage(token: String): String = JSONObject()
        .put("topic", "realtime:chat-$chatId")
        .put("event", "phx_join")
        .put("ref", "1")
        .put(
            "payload",
            JSONObject()
                .put(
                    "config",
                    JSONObject()
                        .put("broadcast", JSONObject().put("ack", false).put("self", false))
                        .put("presence", JSONObject().put("key", ""))
                        .put(
                            "postgres_changes",
                            JSONArray().put(
                                JSONObject().put("event", "*").put("schema", "public")
                                    .put("table", "messages").put("filter", "chat_id=eq.$chatId")
                            )
                        )
                )
                .put("access_token", token)
        ).toString()

    private val heartbeat = JSONObject()
        .put("topic", "phoenix").put("event", "heartbeat").put("payload", JSONObject()).put("ref", "hb")
        .toString()

    /** Работает, пока не отменят корутину; при обрыве переподключается сам. */
    suspend fun run() {
        var pause = 2000L
        while (currentCoroutineContext().isActive) {
            val token = tokenProvider() ?: return
            val closed = CompletableDeferred<Unit>()
            val wsUrl = config.url.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") +
                "/realtime/v1/websocket?apikey=${config.anonKey}&vsn=1.0.0"
            val socket: WebSocket = http.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(joinMessage(token))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val message = runCatching { JSONObject(text) }.getOrNull() ?: return
                    when (message.optString("event")) {
                        "phx_reply" -> if (message.optString("ref") == "1") {
                            connected = message.optJSONObject("payload")?.optString("status") == "ok"
                            if (!connected) closed.complete(Unit)
                        }
                        "postgres_changes" -> onChange()
                        "phx_close", "phx_error" -> closed.complete(Unit)
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    closed.complete(Unit)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    closed.complete(Unit)
                }
            })
            try {
                coroutineScope {
                    val beat = launch {
                        while (true) {
                            delay(25_000)
                            socket.send(heartbeat)
                        }
                    }
                    // раз в 50 минут переподключаемся, чтобы взять свежий токен
                    withTimeoutOrNull(50 * 60_000L) { closed.await() }
                    beat.cancel()
                }
            } finally {
                if (connected) pause = 2000L
                connected = false
                socket.close(1000, null)
            }
            delay(pause)
            pause = minOf(pause * 2, 30_000L)
        }
    }
}
