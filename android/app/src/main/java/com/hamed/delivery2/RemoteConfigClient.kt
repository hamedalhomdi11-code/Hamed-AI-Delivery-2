package com.hamed.delivery2

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Fetches declarative configuration only. It cannot download or execute native code.
 * The payload is HMAC-verified with the existing per-device bridge token before use.
 */
data class RemoteWorkflow(val id:String,val labelAr:String,val labelEn:String,val action:String)

object RemoteConfigClient {
    private val allowedWorkflowActions=setOf("fit_route","recenter_map","show_dashboard")
    private const val PREFS = "hamed_remote_config"
    private const val PAYLOAD_KEY = "signed_payload"
    private const val SIGNATURE_KEY = "signature"
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    fun fetch(context: Context, deviceToken: String): JSONObject? {
        if (deviceToken.isBlank()) return null
        val request = Request.Builder()
            .url("${HamedBridgeClient.BASE_URL}/v1/config")
            .header("X-Device-Token", deviceToken)
            .get()
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val envelope = JSONObject(response.body?.string().orEmpty())
                val payload = envelope.getString("payload")
                val signature = envelope.getString("signature")
                val config = verifyPayload(payload, signature, deviceToken) ?: return null
                if (!isCompatible(context, config)) return null
                rememberVersion(context, config)
                context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(PAYLOAD_KEY, payload)
                    .putString(SIGNATURE_KEY, signature)
                    .apply()
                applyFeaturePolicy(context, config)
                config
            }
        }.getOrNull()
    }

    fun workflows(config: JSONObject?): List<RemoteWorkflow> {
        val array=config?.optJSONArray("workflows") ?: return emptyList()
        val seen=mutableSetOf<String>()
        val result=mutableListOf<RemoteWorkflow>()
        for(index in 0 until minOf(array.length(),8)) {
            val item=array.optJSONObject(index) ?: continue
            val id=item.optString("id").take(64)
            val action=item.optString("action")
            if(id.isBlank() || id in seen || action !in allowedWorkflowActions) continue
            val labelAr=item.optString("label_ar").take(80)
            val labelEn=item.optString("label_en").take(80)
            if(labelAr.isBlank() || labelEn.isBlank()) continue
            seen.add(id)
            result.add(RemoteWorkflow(id,labelAr,labelEn,action))
        }
        return result
    }

    fun cached(context: Context, deviceToken: String): JSONObject? {
        if (deviceToken.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(PAYLOAD_KEY, null) ?: return null
        val signature = prefs.getString(SIGNATURE_KEY, null) ?: return null
        val config = verifyPayload(payload, signature, deviceToken) ?: return null
        if (!isCompatible(context, config)) return null
        rememberVersion(context, config)
        applyFeaturePolicy(context, config)
        return config
    }

    internal fun verifyPayload(payload: String, signature: String, token: String): JSONObject? = runCatching {
        val bytes = java.util.Base64.getDecoder().decode(payload)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(token.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val expected = mac.doFinal(bytes)
        val supplied = signature.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (!MessageDigest.isEqual(expected, supplied)) return null
        val config = JSONObject(bytes.toString(Charsets.UTF_8))
        if (config.optInt("schema_version", -1) != 1) return null
        config
    }.getOrNull()

    private fun applyFeaturePolicy(context: Context, config: JSONObject) {
        val features = config.optJSONObject("features") ?: JSONObject()
        context.applicationContext.getSharedPreferences("gps_blackbox", Context.MODE_PRIVATE).edit()
            .putBoolean("remote_enabled", features.optBoolean("gps_black_box", true)).apply()
        context.applicationContext.getSharedPreferences("cluster_learning", Context.MODE_PRIVATE).edit()
            .putBoolean("remote_enabled", features.optBoolean("local_cluster_learning", true)).apply()
    }

    private fun isCompatible(context: Context, config: JSONObject): Boolean {
        val currentVersion = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionCode
        }.getOrDefault(0)
        if (currentVersion < config.optInt("minimum_app_version_code", Int.MAX_VALUE)) return false
        val highest = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("highest_config_version", 0)
        return config.optInt("config_version", 0) >= highest
    }

    private fun rememberVersion(context: Context, config: JSONObject) {
        val incoming = config.optInt("config_version", 0)
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val highest = prefs.getInt("highest_config_version", 0)
        if (incoming > highest) prefs.edit().putInt("highest_config_version", incoming).apply()
    }
}
