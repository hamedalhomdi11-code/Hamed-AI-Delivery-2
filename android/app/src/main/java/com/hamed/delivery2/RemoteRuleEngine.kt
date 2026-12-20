package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * Safe, deterministic interpreter for remotely supplied ranking rules.
 *
 * This is data, not executable code: only the operators and feature names below
 * can be evaluated. Unknown operators, missing values, oversized rule sets and
 * non-finite numbers reject the entire ruleset.
 */
data class RemoteScoreInput(
    val distanceMeters: Double,
    val demand: Double,
    val popularity: Double,
    val variety: Double,
    val accessibility: Double,
    val timeFit: Double,
    val restaurantCount: Double,
    val localPreference: Double = 0.5
)

data class RemoteScoreResult(
    val score: Double,
    val matchedRules: List<String>,
    val rulesVersion: Int
)

object RemoteRuleEngine {
    private val featureReaders: Map<String, (RemoteScoreInput) -> Double> = mapOf(
        "distance_meters" to { it.distanceMeters },
        "demand" to { it.demand },
        "popularity" to { it.popularity },
        "variety" to { it.variety },
        "accessibility" to { it.accessibility },
        "time_fit" to { it.timeFit },
        "restaurant_count" to { it.restaurantCount },
        "local_preference" to { it.localPreference }
    )

    private const val MAX_RULES = 32
    private const val MAX_WEIGHT = 100.0

    fun evaluate(json: JSONObject, input: RemoteScoreInput): RemoteScoreResult? = runCatching {
        require(json.optInt("schema_version", -1) == 1)
        val version = json.optInt("rules_version", -1)
        require(version > 0)
        val rules = json.optJSONArray("rules") ?: JSONArray()
        require(rules.length() in 1..MAX_RULES)
        var score = 0.0
        val matched = mutableListOf<String>()
        for (index in 0 until rules.length()) {
            val rule = rules.getJSONObject(index)
            val id = rule.optString("id")
            require(id.matches(Regex("[A-Za-z0-9_-]{1,48}")))
            val feature = rule.optString("feature")
            val reader = featureReaders[feature] ?: error("Unsupported feature")
            val actual = reader(input)
            require(actual.isFinite())
            val op = rule.optString("operator")
            val threshold = rule.optDouble("threshold", Double.NaN)
            require(threshold.isFinite())
            val weight = rule.optDouble("weight", Double.NaN)
            require(weight.isFinite() && weight in -MAX_WEIGHT..MAX_WEIGHT)
            val matches = when (op) {
                "gte" -> actual >= threshold
                "gt" -> actual > threshold
                "lte" -> actual <= threshold
                "lt" -> actual < threshold
                "eq" -> actual == threshold
                else -> error("Unsupported operator")
            }
            if (matches) {
                score += weight
                matched += id
            }
        }
        require(score.isFinite())
        RemoteScoreResult(score, matched, version)
    }.getOrNull()

    fun normalizedScore(raw: Double, minimum: Double, maximum: Double): Double? {
        if (!raw.isFinite() || !minimum.isFinite() || !maximum.isFinite() || maximum <= minimum) return null
        return ((raw - minimum) / (maximum - minimum)).coerceIn(0.0, 1.0)
    }
}
