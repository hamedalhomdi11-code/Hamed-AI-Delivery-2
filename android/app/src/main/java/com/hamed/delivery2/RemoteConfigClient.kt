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
internal fun remoteConfigPollIntervalMillis(economyMode:Boolean):Long =
    if(economyMode) 60*60*1000L else 15*60*1000L

data class RemoteWorkflow(val id:String,val labelAr:String,val labelEn:String,val action:String,val steps:List<String> = listOf(action))

object RemoteWorkflowPolicy {
    private val allowedActions=setOf("fit_route","recenter_map","zoom_in","zoom_out","show_dashboard","diagnostic_self_check","get_device_location","get_device_time","get_device_diagnostics","start_wait_timer","stop_wait_timer","rollback_remote_experience")
    private val sequenceSafeActions=setOf("fit_route","recenter_map","zoom_in","zoom_out","show_dashboard","diagnostic_self_check")
    fun validate(rows:List<Map<String,String>>):List<RemoteWorkflow> {
        val seen=mutableSetOf<String>()
        return rows.take(8).mapNotNull { row ->
            val id=row["id"].orEmpty().take(64)
            val steps=row["steps"].orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }
            val action=row["action"].orEmpty().ifBlank { steps.firstOrNull().orEmpty() }
            val resolvedSteps=if(steps.isEmpty()) listOf(action) else steps
            val labelAr=row["label_ar"].orEmpty().take(80)
            val labelEn=row["label_en"].orEmpty().take(80)
            val validSequence=resolvedSteps.size in 1..5 && resolvedSteps.all { it in allowedActions } &&
                (resolvedSteps.size==1 || resolvedSteps.all { it in sequenceSafeActions })
            if(id.isBlank() || id in seen || !validSequence || action!=resolvedSteps.first() || labelAr.isBlank() || labelEn.isBlank()) null
            else { seen.add(id); RemoteWorkflow(id,labelAr,labelEn,action,resolvedSteps) }
        }
    }
}

object RemoteConfigClient {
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
                val prefs=context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val highest=prefs.getInt("highest_config_version",0)
                val version=config.optInt("config_version",0)
                prefs.edit()
                    .putString(PAYLOAD_KEY, payload)
                    .putString(SIGNATURE_KEY, signature)
                    .putInt("highest_config_version",maxOf(highest,version))
                    .apply()
                val rankingApplied=applyFeaturePolicy(context, config)
                if(version>highest) recordConfigAudit(context,config,payload,rankingApplied)
                config
            }
        }.getOrNull()
    }

    fun workflows(config: JSONObject?): List<RemoteWorkflow> {
        val array=config?.optJSONArray("workflows") ?: return emptyList()
        val rows=(0 until minOf(array.length(),8)).mapNotNull { index ->
            val item=array.optJSONObject(index) ?: return@mapNotNull null
            mapOf("id" to item.optString("id"),"action" to item.optString("action"),
                "label_ar" to item.optString("label_ar"),"label_en" to item.optString("label_en"),
                "steps" to item.optJSONArray("steps")?.let { steps -> (0 until steps.length()).map { steps.optString(it) }.joinToString(",") }.orEmpty())
        }
        return RemoteWorkflowPolicy.validate(rows)
    }

    fun cached(context: Context, deviceToken: String): JSONObject? {
        if (deviceToken.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val payload = prefs.getString(PAYLOAD_KEY, null) ?: return null
        val signature = prefs.getString(SIGNATURE_KEY, null) ?: return null
        val config = verifyPayload(payload, signature, deviceToken) ?: return null
        if (!isCompatible(context, config)) return null
        applyFeaturePolicy(context, config)
        return config
    }

    internal fun verifyHmacPayload(payload: String, signature: String, token: String): ByteArray? = runCatching {
        val bytes = java.util.Base64.getDecoder().decode(payload)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(token.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val expected = mac.doFinal(bytes)
        val supplied = signature.chunked(2).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (!MessageDigest.isEqual(expected, supplied)) return null
        bytes
    }.getOrNull()

    internal fun verifyPayload(payload: String, signature: String, token: String): JSONObject? {
        val bytes=verifyHmacPayload(payload,signature,token) ?: return null
        return runCatching {
            val config=JSONObject(bytes.toString(Charsets.UTF_8))
            if(config.optInt("schema_version",-1)!=1) null else config
        }.getOrNull()
    }

    private fun applyFeaturePolicy(context: Context, config: JSONObject):Boolean {
        val features = config.optJSONObject("features") ?: JSONObject()
        context.applicationContext.getSharedPreferences("gps_blackbox", Context.MODE_PRIVATE).edit()
            .putBoolean("remote_enabled", features.optBoolean("gps_black_box", true)).apply()
        context.applicationContext.getSharedPreferences("cluster_learning", Context.MODE_PRIVATE).edit()
            .putBoolean("remote_enabled", features.optBoolean("local_cluster_learning", true)).apply()
        return runCatching { CourierRules.applyRemoteRankingConfig(config.optJSONObject("ranking")) }.getOrDefault(false)
    }

    private fun recordConfigAudit(context:Context,config:JSONObject,payload:String,rankingApplied:Boolean) {
        val prefs=context.applicationContext.getSharedPreferences("hamed_remote_config_audit",Context.MODE_PRIVATE)
        val history=runCatching { org.json.JSONArray(prefs.getString("history","[]")) }.getOrElse { org.json.JSONArray() }
        val digest=runCatching {
            val bytes=java.util.Base64.getDecoder().decode(payload)
            java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        }.getOrDefault("unavailable")
        history.put(JSONObject()
            .put("version",config.optInt("config_version",0))
            .put("applied_at",System.currentTimeMillis())
            .put("sha256",digest)
            .put("ranking_applied",rankingApplied)
            .put("workflow_count",config.optJSONArray("workflows")?.length() ?: 0))
        while(history.length()>20) history.remove(0)
        prefs.edit().putString("history",history.toString()).apply()
    }

    fun configAuditHistory(context:Context):org.json.JSONArray {
        val prefs=context.applicationContext.getSharedPreferences("hamed_remote_config_audit",Context.MODE_PRIVATE)
        return runCatching { org.json.JSONArray(prefs.getString("history","[]")) }.getOrElse { org.json.JSONArray() }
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


}
