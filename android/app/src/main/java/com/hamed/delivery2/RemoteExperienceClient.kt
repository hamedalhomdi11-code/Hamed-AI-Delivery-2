package com.hamed.delivery2

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Fetches signed declarative UI packages. New versions are staged for preview;
 * replacing the active home experience requires an explicit in-app activation.
 * The previous known-good package is retained for local rollback and offline recovery.
 */
object RemoteExperienceClient {
    private const val PREFS = "hamed_remote_experience"
    private const val ACTIVE = "active_payload"
    private const val ACTIVE_SIGNATURE = "active_signature"
    private const val LAST_GOOD = "last_good_payload"
    private const val LAST_GOOD_SIGNATURE = "last_good_signature"
    private const val ACTIVE_VERSION = "active_version"
    private const val STAGED = "staged_payload"
    private const val STAGED_SIGNATURE = "staged_signature"
    private const val STAGED_VERSION = "staged_version"
    private const val AUDIT_HISTORY = "audit_history"
    private const val ACTIVATION_IN_PROGRESS = "activation_in_progress"
    private const val ACTIVE_HEALTHY = "active_healthy"

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    fun fetch(context: Context, deviceToken: String): RemoteExperiencePackage? {
        if (deviceToken.isBlank()) return null
        return runCatching {
            val request = Request.Builder()
                .url("${HamedBridgeClient.BASE_URL}/v1/experience")
                .header("X-Device-Token", deviceToken)
                .get().build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val envelope = JSONObject(response.body?.string().orEmpty())
                val payload = envelope.getString("payload")
                val signature = envelope.getString("signature")
                val bytes = RemoteConfigClient.verifyHmacPayload(payload, signature, deviceToken) ?: return null
                val parsed = RemoteExperiencePolicy.parseAndValidate(JSONObject(bytes.toString(Charsets.UTF_8)), hostVersionCode(context)) ?: return null
                val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val activeVersion = prefs.getInt(ACTIVE_VERSION, 0)
                val stagedVersion = prefs.getInt(STAGED_VERSION, 0)
                val highestSeen = maxOf(activeVersion, stagedVersion)
                if (parsed.version < highestSeen) return null
                if (parsed.version == activeVersion) return staged(context, deviceToken)
                if (parsed.version == stagedVersion) return staged(context, deviceToken)
                val saved = prefs.edit()
                    .putString(STAGED, payload)
                    .putString(STAGED_SIGNATURE, signature)
                    .putInt(STAGED_VERSION, parsed.version)
                    .commit()
                if (saved) {
                    recordAudit(context, "staged", parsed.version, payload)
                    parsed
                } else null
            }
        }.getOrNull()
    }

    fun cached(context: Context, deviceToken: String): RemoteExperiencePackage? {
        if (deviceToken.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(ACTIVE, null) ?: return null
        val signature = prefs.getString(ACTIVE_SIGNATURE, null) ?: return null
        if (prefs.getBoolean(ACTIVATION_IN_PROGRESS, false) && !prefs.getBoolean(ACTIVE_HEALTHY, false)) {
            return rollback(context, deviceToken)
        }
        return verify(payload, signature, deviceToken, context) ?: rollback(context, deviceToken)
    }

    fun staged(context: Context, deviceToken: String): RemoteExperiencePackage? {
        if (deviceToken.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(STAGED, null) ?: return null
        val signature = prefs.getString(STAGED_SIGNATURE, null) ?: return null
        return verify(payload, signature, deviceToken, context)
    }

    fun activateStaged(context: Context, deviceToken: String): RemoteExperiencePackage? {
        if (deviceToken.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(STAGED, null) ?: return null
        val signature = prefs.getString(STAGED_SIGNATURE, null) ?: return null
        val candidate = verify(payload, signature, deviceToken, context) ?: return null
        val oldPayload = prefs.getString(ACTIVE, null)
        val oldSignature = prefs.getString(ACTIVE_SIGNATURE, null)
        val editor = prefs.edit()
        if (!oldPayload.isNullOrBlank() && !oldSignature.isNullOrBlank()) {
            editor.putString(LAST_GOOD, oldPayload).putString(LAST_GOOD_SIGNATURE, oldSignature)
        }
        val committed = editor
            .putString(ACTIVE, payload)
            .putString(ACTIVE_SIGNATURE, signature)
            .putInt(ACTIVE_VERSION, candidate.version)
            .putBoolean(ACTIVATION_IN_PROGRESS, true)
            .putBoolean(ACTIVE_HEALTHY, false)
            .remove(STAGED)
            .remove(STAGED_SIGNATURE)
            .remove(STAGED_VERSION)
            .commit()
        if (committed) recordAudit(context, "activated", candidate.version, payload)
        return if (committed) candidate else null
    }

    fun rollback(context: Context, deviceToken: String): RemoteExperiencePackage? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(LAST_GOOD, null)
        val signature = prefs.getString(LAST_GOOD_SIGNATURE, null)
        if (payload.isNullOrBlank() || signature.isNullOrBlank()) {
            if (prefs.getBoolean(ACTIVATION_IN_PROGRESS, false) && !prefs.getBoolean(ACTIVE_HEALTHY, false)) {
                prefs.edit().remove(ACTIVE).remove(ACTIVE_SIGNATURE).putInt(ACTIVE_VERSION, 0)
                    .putBoolean(ACTIVATION_IN_PROGRESS, false).putBoolean(ACTIVE_HEALTHY, true).commit()
                recordAudit(context, "fallback_to_builtin", 0, "")
            }
            return null
        }
        val restored = verify(payload, signature, deviceToken, context) ?: run {
            prefs.edit().remove(ACTIVE).remove(ACTIVE_SIGNATURE).putInt(ACTIVE_VERSION, 0)
                .putBoolean(ACTIVATION_IN_PROGRESS, false).putBoolean(ACTIVE_HEALTHY, true).commit()
            recordAudit(context, "fallback_to_builtin", 0, payload)
            return null
        }
        val activePayload = prefs.getString(ACTIVE, null)
        val activeSignature = prefs.getString(ACTIVE_SIGNATURE, null)
        val committed = prefs.edit()
            .putString(ACTIVE, payload).putString(ACTIVE_SIGNATURE, signature)
            .putInt(ACTIVE_VERSION, restored.version)
            .putBoolean(ACTIVATION_IN_PROGRESS, false)
            .putBoolean(ACTIVE_HEALTHY, true)
            .putString(LAST_GOOD, activePayload).putString(LAST_GOOD_SIGNATURE, activeSignature)
            .commit()
        if (committed) recordAudit(context, "rolled_back", restored.version, payload)
        return if (committed) restored else null
    }

    fun markHealthy(context: Context, version: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(ACTIVE_VERSION, 0) != version) return
        if (!prefs.getBoolean(ACTIVATION_IN_PROGRESS, false)) return
        val changed = prefs.edit()
            .putBoolean(ACTIVATION_IN_PROGRESS, false)
            .putBoolean(ACTIVE_HEALTHY, true)
            .commit()
        if (changed) {
            val payload = prefs.getString(ACTIVE, null).orEmpty()
            recordAudit(context, "health_check_passed", version, payload)
        }
    }

    fun hasRollback(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return !prefs.getString(LAST_GOOD, null).isNullOrBlank() &&
            !prefs.getString(LAST_GOOD_SIGNATURE, null).isNullOrBlank()
    }

    fun auditHistory(context: Context): JSONArray {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(AUDIT_HISTORY, "[]") ?: "[]"
        return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
    }

    private fun recordAudit(context: Context, action: String, version: Int, payload: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = runCatching { JSONArray(prefs.getString(AUDIT_HISTORY, "[]") ?: "[]") }.getOrDefault(JSONArray())
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        existing.put(JSONObject()
            .put("action", action)
            .put("package_version", version)
            .put("timestamp", java.time.Instant.now().toString())
            .put("sha256", digest))
        val bounded = JSONArray()
        val start = (existing.length() - 50).coerceAtLeast(0)
        for (index in start until existing.length()) bounded.put(existing.getJSONObject(index))
        prefs.edit().putString(AUDIT_HISTORY, bounded.toString()).apply()
    }

    private fun verify(payload: String, signature: String, token: String, context: Context): RemoteExperiencePackage? {
        val bytes = RemoteConfigClient.verifyHmacPayload(payload, signature, token) ?: return null
        val json = runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull() ?: return null
        return RemoteExperiencePolicy.parseAndValidate(json, hostVersionCode(context))
    }

    private fun hostVersionCode(context: Context): Int = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionCode
    }.getOrDefault(0)
}
