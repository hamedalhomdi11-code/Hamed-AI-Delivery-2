package com.hamed.delivery2

import android.content.Context
import android.location.Location
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local-only encrypted GPS flight recorder.
 * It deliberately records navigation/location diagnostics only; it never reads audio,
 * messages, credentials, or content from other applications.
 */
object GpsBlackBox {
    private const val KEY_ALIAS = "hamed_gps_blackbox_v1"
    private const val PREFS = "gps_blackbox"
    private const val FILE_NAME = "gps_flight_recorder.enc"
    private const val MAX_BYTES = 1_572_864L
    private const val TARGET_BYTES_AFTER_TRIM = 786_432L
    private val writer = Executors.newSingleThreadExecutor()
    private val sessionId = UUID.randomUUID().toString()

    fun recordRawFix(context: Context, fix: Location, requestStartedAtMillis: Long) {
        val reason = when {
            fix.isFromMockProvider -> "mock_provider"
            fix.time < requestStartedAtMillis -> "stale_before_session"
            !fix.hasAccuracy() -> "missing_accuracy"
            !fix.accuracy.isFinite() || fix.accuracy <= 0f -> "invalid_accuracy"
            fix.accuracy > 45f -> "accuracy_over_limit"
            else -> "submitted_to_motion_filter"
        }
        val event = JSONObject()
            .put("type", "gps_raw_fix")
            .put("session", sessionId)
            .put("event_time_ms", System.currentTimeMillis())
            .put("fix_time_ms", fix.time)
            .put("latitude", fix.latitude)
            .put("longitude", fix.longitude)
            .put("accuracy_m", if (fix.hasAccuracy()) fix.accuracy else JSONObject.NULL)
            .put("speed_mps", if (fix.hasSpeed()) fix.speed else JSONObject.NULL)
            .put("bearing_deg", if (fix.hasBearing()) fix.bearing else JSONObject.NULL)
            .put("provider", fix.provider ?: "unknown")
            .put("mock", fix.isFromMockProvider)
            .put("precheck", reason)
        enqueue(context, event)
    }

    fun recordFilterDecision(context: Context, fixTimeMillis: Long, accepted: Boolean, reason: String) {
        enqueue(context, JSONObject()
            .put("type", "gps_filter_decision")
            .put("session", sessionId)
            .put("event_time_ms", System.currentTimeMillis())
            .put("fix_time_ms", fixTimeMillis)
            .put("accepted", accepted)
            .put("reason", reason))
    }

    fun recordNavigationEvent(context: Context, eventType: String, details: JSONObject) {
        if (eventType.isBlank()) return
        enqueue(context, JSONObject()
            .put("type", eventType.take(64))
            .put("session", sessionId)
            .put("event_time_ms", System.currentTimeMillis())
            .put("details", details))
    }

    fun setPaused(context: Context, paused: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("paused", paused).apply()
    }

    fun isPaused(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("paused", false)

    fun reset(context: Context) {
        val app = context.applicationContext
        writer.execute {
            runCatching { File(app.filesDir, FILE_NAME).delete() }
        }
    }

    private fun enqueue(context: Context, event: JSONObject) {
        val app = context.applicationContext
        if (isPaused(app)) return
        writer.execute {
            runCatching {
                val encryptedLine = encrypt(event.toString(), getOrCreateKey()) + "\n"
                val file = File(app.filesDir, FILE_NAME)
                file.parentFile?.mkdirs()
                if (file.exists() && file.length() + encryptedLine.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
                    val lines = file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.toMutableList()
                    while (lines.isNotEmpty() && lines.sumOf { it.toByteArray(Charsets.UTF_8).size + 1L } > TARGET_BYTES_AFTER_TRIM) {
                        lines.removeAt(0)
                    }
                    file.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"), Charsets.UTF_8)
                }
                file.appendText(encryptedLine, Charsets.UTF_8)
            }
        }
    }

    private fun encrypt(plainText: String, key: SecretKey): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(cipher.iv.size + encrypted.size)
        System.arraycopy(cipher.iv, 0, payload, 0, cipher.iv.size)
        System.arraycopy(encrypted, 0, payload, cipher.iv.size, encrypted.size)
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
