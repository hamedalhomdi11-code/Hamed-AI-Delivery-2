package com.hamed.delivery2

import android.content.Context
import android.os.Handler
import android.os.Looper
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object HamedBridgeClient {
    internal const val BASE_URL = "https://hamed-ai-delivery2-chatgpt-bridge.onrender.com"
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var socket: WebSocket? = null
    @Volatile private var token: String? = null
    @Volatile private var listener: ((JSONObject) -> Unit)? = null
    @Volatile private var stopped = true
    @Volatile var connected = false
        private set

    fun pair(code: String): String {
        val body = JSONObject().put("code", code).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url("$BASE_URL/v1/pair").post(body).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("Pairing failed (${response.code})")
            return JSONObject(raw).getString("device_token")
        }
    }

    fun connect(context: Context, deviceToken: String, onCommand: (JSONObject) -> Unit) {
        token = deviceToken
        listener = onCommand
        stopped = false
        openSocket()
    }

    private fun openSocket() {
        if (stopped || socket != null) return
        val currentToken = token ?: return
        val request = Request.Builder().url(BASE_URL.replaceFirst("https://", "wss://") + "/device/ws")
            .header("Authorization", "Bearer $currentToken").build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connected = true
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { JSONObject(text) }.getOrNull()?.let { msg ->
                    if (msg.optString("type") == "command") main.post { listener?.invoke(msg) }
                }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                connected = false
                socket = null
                scheduleReconnect()
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                connected = false
                socket = null
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (!stopped) main.postDelayed({ openSocket() }, 5000L)
    }

    fun sendState(payload: JSONObject) {
        socket?.send(JSONObject().put("type", "state").put("payload", payload).toString())
    }

    fun acknowledge(id: String, ok: Boolean, message: String) {
        acknowledgeResult(id, ok, JSONObject().put("message", message))
    }

    fun acknowledgeAccepted(id: String, message: String) {
        acknowledgePhase(id, "accepted", true, JSONObject().put("message", message))
    }

    fun acknowledgeResult(id: String, ok: Boolean, result: JSONObject) {
        acknowledgePhase(id, if (ok) "completed" else "failed", ok, result)
    }

    fun acknowledgePhase(id: String, phase: String, ok: Boolean, result: JSONObject) {
        socket?.send(JSONObject().put("type", "ack").put("id", id).put("ok", ok)
            .put("phase", phase).put("result", result).toString())
    }

    fun disconnect() {
        stopped = true
        connected = false
        socket?.close(1000, "user disconnected")
        socket = null
        listener = null
        token = null
    }
}
