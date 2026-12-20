package com.hamed.delivery2

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Signed, monotonic staging and rollback for the independently versioned remote
 * Compose runtime. The stored envelope is always re-verified before interpretation.
 */
object RemoteAppRuntimeClient {
    private const val PREFS = "hamed_remote_app_runtime"
    private const val ACTIVE = "active_envelope"
    private const val LAST_GOOD = "last_good_envelope"
    private const val STAGED = "staged_envelope"
    private const val ACTIVE_VERSION = "active_version"
    private const val STAGED_VERSION = "staged_version"
    private const val ACTIVATING = "activation_in_progress"
    private const val HEALTHY = "active_healthy"

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    fun fetch(context: Context, token: String): RemoteAppRuntime.ScreenPackage? {
        if (token.isBlank()) return null
        return runCatching {
            val request = Request.Builder()
                .url("${HamedBridgeClient.BASE_URL}/v1/experience")
                .header("X-Device-Token", token)
                .get().build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val envelope = JSONObject(response.body?.string().orEmpty())
                val payload = envelope.getString("payload")
                val signature = envelope.getString("signature")
                val root = verifyEnvelope(payload, signature, token) ?: return null
                val parsed = parseRuntime(root) ?: return null
                val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val highest = maxOf(prefs.getInt(ACTIVE_VERSION, 0), prefs.getInt(STAGED_VERSION, 0))
                if (parsed.version <= highest) return staged(context, token)
                val saved = prefs.edit()
                    .putString(STAGED, JSONObject().put("payload", payload).put("signature", signature).toString())
                    .putInt(STAGED_VERSION, parsed.version)
                    .commit()
                if (saved) parsed else null
            }
        }.getOrNull()
    }

    fun cached(context: Context, token: String): RemoteAppRuntime.ScreenPackage? {
        if (token.isBlank()) return null
        val prefs = prefs(context)
        if (prefs.getBoolean(ACTIVATING, false) && !prefs.getBoolean(HEALTHY, false)) {
            return rollback(context, token)
        }
        val raw = prefs.getString(ACTIVE, null) ?: return null
        return parseStoredEnvelope(raw, token) ?: rollback(context, token)
    }

    fun staged(context: Context, token: String): RemoteAppRuntime.ScreenPackage? {
        if (token.isBlank()) return null
        val raw = prefs(context).getString(STAGED, null) ?: return null
        return parseStoredEnvelope(raw, token)
    }

    fun activateStaged(context: Context, token: String): RemoteAppRuntime.ScreenPackage? {
        if (token.isBlank()) return null
        val prefs = prefs(context)
        val stagedEnvelope = prefs.getString(STAGED, null) ?: return null
        val candidate = parseStoredEnvelope(stagedEnvelope, token) ?: return null
        val current = prefs.getString(ACTIVE, null)
        val editor = prefs.edit()
        if (!current.isNullOrBlank()) editor.putString(LAST_GOOD, current)
        val committed = editor
            .putString(ACTIVE, stagedEnvelope)
            .putInt(ACTIVE_VERSION, candidate.version)
            .remove(STAGED)
            .remove(STAGED_VERSION)
            .putBoolean(ACTIVATING, true)
            .putBoolean(HEALTHY, false)
            .commit()
        return if (committed) candidate else null
    }

    fun rollback(context: Context, token: String): RemoteAppRuntime.ScreenPackage? {
        val prefs = prefs(context)
        val previous = prefs.getString(LAST_GOOD, null)
        if (previous.isNullOrBlank()) {
            prefs.edit().remove(ACTIVE).putInt(ACTIVE_VERSION, 0)
                .putBoolean(ACTIVATING, false).putBoolean(HEALTHY, true).commit()
            return null
        }
        val restored = parseStoredEnvelope(previous, token) ?: run {
            prefs.edit().remove(ACTIVE).putInt(ACTIVE_VERSION, 0)
                .putBoolean(ACTIVATING, false).putBoolean(HEALTHY, true).commit()
            return null
        }
        val current = prefs.getString(ACTIVE, null)
        val committed = prefs.edit()
            .putString(ACTIVE, previous)
            .putInt(ACTIVE_VERSION, restored.version)
            .putString(LAST_GOOD, current)
            .putBoolean(ACTIVATING, false)
            .putBoolean(HEALTHY, true)
            .commit()
        return if (committed) restored else null
    }

    fun markHealthy(context: Context, version: Int) {
        val prefs = prefs(context)
        if (prefs.getInt(ACTIVE_VERSION, 0) != version || !prefs.getBoolean(ACTIVATING, false)) return
        prefs.edit().putBoolean(ACTIVATING, false).putBoolean(HEALTHY, true).commit()
    }

    fun hasRollback(context: Context): Boolean =
        !prefs(context).getString(LAST_GOOD, null).isNullOrBlank()

    private fun parseStoredEnvelope(raw: String, token: String): RemoteAppRuntime.ScreenPackage? =
        runCatching {
            val envelope = JSONObject(raw)
            val root = verifyEnvelope(envelope.getString("payload"), envelope.getString("signature"), token)
                ?: return null
            parseRuntime(root)
        }.getOrNull()

    private fun verifyEnvelope(payload: String, signature: String, token: String): JSONObject? {
        val bytes = RemoteConfigClient.verifyHmacPayload(payload, signature, token) ?: return null
        return runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull()
    }

    private fun parseRuntime(root: JSONObject): RemoteAppRuntime.ScreenPackage? {
        val runtime = root.optJSONObject("remote_runtime") ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(runtime.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return RemoteAppRuntime.parse(runtime, digest).getOrNull()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
