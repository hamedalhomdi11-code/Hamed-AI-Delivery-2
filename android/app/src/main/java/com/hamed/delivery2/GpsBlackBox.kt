package com.hamed.delivery2

import android.content.Context
import android.location.Location
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypted, bounded, local-only navigation flight recorder.
 * No audio, messages, credentials, or data from other applications are collected.
 */
object GpsBlackBox {
    private const val KEY_ALIAS = "hamed_gps_blackbox_v1"
    private const val PREFS = "gps_blackbox"
    private const val FILE_NAME = "gps_flight_recorder.enc"
    private const val DEFAULT_MAX_BYTES = 2_097_152L
    private const val MIN_MAX_BYTES = 262_144L
    private const val MAX_MAX_BYTES = 8_388_608L
    private const val IV_BYTES = 12
    private val droppedEvents = AtomicLong(0L)
    private val writer = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(512),
        ThreadFactory { task -> Thread(task, "hamed-gps-blackbox").apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy()
    )
    private val sessionId = UUID.randomUUID().toString()
    private val sequence = AtomicLong(0L)

    fun droppedEventCount(): Long = droppedEvents.get()

    fun retentionMegabytes(context: Context): Int {
        val bytes=context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("max_bytes",DEFAULT_MAX_BYTES).coerceIn(MIN_MAX_BYTES,MAX_MAX_BYTES)
        return (bytes/(1024L*1024L)).toInt().coerceAtLeast(1)
    }

    fun setRetentionMegabytes(context: Context, megabytes: Int) {
        val bytes=(megabytes.coerceIn(1,8)*1024L*1024L).coerceIn(MIN_MAX_BYTES,MAX_MAX_BYTES)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong("max_bytes",bytes).apply()
    }

    fun recordRawFix(context: Context, fix: Location, requestStartedAtMillis: Long) {
        val reason = when {
            !fix.latitude.isFinite() || fix.latitude !in -90.0..90.0 ||
                !fix.longitude.isFinite() || fix.longitude !in -180.0..180.0 -> "invalid_coordinates"
            fix.isFromMockProvider -> "mock_provider"
            fix.time < requestStartedAtMillis -> "stale_before_session"
            !fix.hasAccuracy() -> "missing_accuracy"
            !fix.accuracy.isFinite() || fix.accuracy <= 0f -> "invalid_accuracy"
            fix.accuracy > 45f -> "accuracy_over_limit"
            else -> "submitted_to_motion_filter"
        }
        enqueue(context, event("gps_raw_fix")
            .put("fix_time_ms", fix.time)
            .put("fix_elapsed_realtime_ns", fix.elapsedRealtimeNanos)
            .put("latitude", fix.latitude)
            .put("longitude", fix.longitude)
            .put("accuracy_m", if (fix.hasAccuracy()) fix.accuracy else JSONObject.NULL)
            .put("speed_mps", if (fix.hasSpeed()) fix.speed else JSONObject.NULL)
            .put("bearing_deg", if (fix.hasBearing()) fix.bearing else JSONObject.NULL)
            .put("provider", fix.provider ?: "unknown")
            .put("mock", fix.isFromMockProvider)
            .put("precheck", reason))
    }

    fun recordFilterDecision(context: Context, fixTimeMillis: Long, accepted: Boolean, reason: String) {
        enqueue(context, event("gps_filter_decision")
            .put("fix_time_ms", fixTimeMillis)
            .put("accepted", accepted)
            .put("reason", reason.take(96)))
    }

    fun recordFilteredFix(
        context: Context,
        fixTimeMillis: Long,
        latitude: Double,
        longitude: Double,
        accuracyM: Float,
        speedMps: Float,
        bearingDeg: Float
    ) {
        enqueue(context, event("gps_filtered_fix")
            .put("fix_time_ms", fixTimeMillis)
            .put("latitude", latitude)
            .put("longitude", longitude)
            .put("accuracy_m", accuracyM)
            .put("speed_mps", speedMps)
            .put("bearing_deg", bearingDeg))
    }

    fun recordNavigationEvent(context: Context, eventType: String, details: JSONObject) {
        if (eventType.isBlank()) return
        enqueue(context, event(eventType.take(64)).put("details", details))
    }

    fun setPaused(context: Context, paused: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("paused", paused).apply()
    }

    fun isPaused(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean("paused", false) || !prefs.getBoolean("remote_enabled", true)
    }

    /** Must be called from an IO dispatcher; waits for queued writes before reading. */
    fun readEvents(context: Context, limit: Int = 1000): List<JSONObject> {
        val app = context.applicationContext
        return runCatching { writer.submit<List<JSONObject>> {
            val file = File(app.filesDir, FILE_NAME)
            if (!file.exists()) return@submit emptyList()
            val key = getExistingKey() ?: return@submit emptyList()
            file.useLines { lines ->
                lines.filter { it.isNotBlank() }
                    .mapNotNull { line -> runCatching { decrypt(line, key) }.getOrNull() }
                    .mapNotNull { json -> runCatching { JSONObject(json) }.getOrNull() }
                    .toList()
                    .takeLast(limit.coerceIn(1, 10_000))
            }
        }.get(20, TimeUnit.SECONDS) }.getOrDefault(emptyList())
    }

    fun reset(context: Context) {
        val app = context.applicationContext
        // A user-requested reset supersedes queued diagnostic writes and must not be blocked by a full queue.
        writer.queue.clear()
        sequence.set(0L)
        runCatching { writer.execute { runCatching { File(app.filesDir, FILE_NAME).delete() } } }
    }

    private fun event(type: String): JSONObject = JSONObject()
        .put("schema_version", 1)
        .put("type", type)
        .put("session", sessionId)
        .put("sequence", sequence.incrementAndGet())
        .put("event_time_ms", System.currentTimeMillis())
        .put("elapsed_realtime_ms", SystemClock.elapsedRealtime())
        .put("dropped_events_before", droppedEvents.get())

    private fun enqueue(context: Context, event: JSONObject) {
        val app = context.applicationContext
        if (isPaused(app)) return
        try {
            writer.execute {
                runCatching {
                    val encryptedLine = encrypt(event.toString(), getOrCreateKey()) + "\n"
                val file = File(app.filesDir, FILE_NAME)
                file.parentFile?.mkdirs()
                val maxBytes=app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong("max_bytes",DEFAULT_MAX_BYTES).coerceIn(MIN_MAX_BYTES,MAX_MAX_BYTES)
                val trimTarget=maxBytes/2L
                if (file.exists() && file.length() + encryptedLine.toByteArray(Charsets.UTF_8).size > maxBytes) {
                    val lines = file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.toMutableList()
                    while (lines.isNotEmpty() &&
                        lines.sumOf { it.toByteArray(Charsets.UTF_8).size + 1L } > trimTarget
                    ) lines.removeAt(0)
                    file.writeText(lines.joinToString("\n", postfix = if (lines.isEmpty()) "" else "\n"), Charsets.UTF_8)
                }
                    file.appendText(encryptedLine, Charsets.UTF_8)
                }.onFailure { droppedEvents.incrementAndGet() }
            }
        } catch (_: RejectedExecutionException) {
            droppedEvents.incrementAndGet()
        }
    }

    internal fun encrypt(plainText: String, key: SecretKey): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(cipher.iv.size + encrypted.size)
        System.arraycopy(cipher.iv, 0, payload, 0, cipher.iv.size)
        System.arraycopy(encrypted, 0, payload, cipher.iv.size, encrypted.size)
        return java.util.Base64.getEncoder().withoutPadding().encodeToString(payload)
    }

    internal fun decrypt(encoded: String, key: SecretKey): String {
        val payload = java.util.Base64.getDecoder().decode(encoded)
        require(payload.size > IV_BYTES + 16) { "Invalid encrypted event" }
        val iv = payload.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(payload, IV_BYTES, payload.size - IV_BYTES).toString(Charsets.UTF_8)
    }

    private fun getExistingKey(): SecretKey? {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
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
