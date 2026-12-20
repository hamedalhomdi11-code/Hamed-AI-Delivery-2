package com.hamed.delivery2

import android.content.Context
import org.json.JSONObject

/**
 * Bounded on-device preference learning. Only opaque local cluster IDs and aggregate
 * counters are stored; no coordinates, order details, or user identity are retained.
 */
object ClusterLearningStore {
    private const val PREFS = "cluster_learning"
    private const val STATE_KEY = "aggregate_state"
    @Volatile private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun isPaused(): Boolean {
        val p = prefs() ?: return true
        return p.getBoolean("paused", false) || !p.getBoolean("remote_enabled", true)
    }

    fun setPaused(paused: Boolean) {
        prefs()?.edit()?.putBoolean("paused", paused)?.apply()
    }

    fun reset() {
        prefs()?.edit()?.remove(STATE_KEY)?.apply()
    }

    fun recordSelection(clusterId: String) = update(clusterId) { it.put("selections", it.optInt("selections") + 1) }
    fun recordPositiveOutcome(clusterId: String) = update(clusterId) { it.put("positive", it.optInt("positive") + 1) }
    fun recordNegativeOutcome(clusterId: String) = update(clusterId) { it.put("negative", it.optInt("negative") + 1) }

    /** Small bounded adjustment; never overwhelms mapped quality, brand priority or distance. */
    fun adjustment(clusterId: String): Double {
        val root = readState()
        val row = root.optJSONObject(clusterId) ?: return 1.0
        val positive = row.optInt("positive").coerceIn(0, 20)
        val negative = row.optInt("negative").coerceIn(0, 20)
        return (1.0 + positive * 0.01 - negative * 0.0125).coerceIn(0.80, 1.20)
    }

    private fun update(clusterId: String, change: (JSONObject) -> Unit) {
        if (clusterId.isBlank() || isPaused()) return
        val root = readState()
        val row = root.optJSONObject(clusterId) ?: JSONObject()
        change(row)
        root.put(clusterId, row)
        prefs()?.edit()?.putString(STATE_KEY, root.toString())?.apply()
    }

    private fun readState(): JSONObject = runCatching {
        JSONObject(prefs()?.getString(STATE_KEY, "{}") ?: "{}")
    }.getOrDefault(JSONObject())

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
