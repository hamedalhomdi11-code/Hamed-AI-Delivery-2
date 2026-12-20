package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RemoteRuleEngineTest {
    private val input = RemoteScoreInput(
        distanceMeters = 800.0, demand = 0.9, popularity = 0.8,
        variety = 0.7, accessibility = 0.9, timeFit = 0.95, restaurantCount = 14.0
    )

    @Test fun appliesRemoteRulesDeterministically() {
        val rules = JSONObject()
            .put("schema_version", 1)
            .put("rules_version", 4)
            .put("rules", JSONArray()
                .put(JSONObject().put("id", "demand-high").put("feature", "demand").put("operator", "gte").put("threshold", 0.8).put("weight", 30))
                .put(JSONObject().put("id", "nearby").put("feature", "distance_meters").put("operator", "lte").put("threshold", 1000).put("weight", 20))
                .put(JSONObject().put("id", "variety").put("feature", "variety").put("operator", "gte").put("threshold", 0.8).put("weight", 10)))
        val result = RemoteRuleEngine.evaluate(rules, input)
        assertNotNull("valid rule package should be accepted", result)
        assertEquals(50.0, result!!.score, 0.0)
        assertEquals(listOf("demand-high", "nearby"), result.matchedRules)
        assertEquals(4, result.rulesVersion)
    }

    @Test fun supportsLocalPreferenceAsASeparateMeasuredFeature() {
        val rules = JSONObject().put("schema_version", 1).put("rules_version", 5)
            .put("rules", JSONArray().put(
                JSONObject().put("id", "positive-feedback")
                    .put("feature", "local_preference").put("operator", "gte")
                    .put("threshold", 0.65).put("weight", 3)
            ))
        val positive = RemoteRuleEngine.evaluate(rules, input.copy(localPreference = 0.8))
        val neutral = RemoteRuleEngine.evaluate(rules, input.copy(localPreference = 0.5))
        assertEquals(3.0, positive!!.score, 0.0)
        assertEquals(0.0, neutral!!.score, 0.0)
    }

    @Test fun rejectsUnknownFeaturesAndOperators() {
        val badFeature = JSONObject().put("schema_version", 1).put("rules_version", 1)
            .put("rules", JSONArray().put(JSONObject().put("id", "x").put("feature", "arbitrary_code").put("operator", "gte").put("threshold", 1).put("weight", 1)))
        val badOperator = JSONObject().put("schema_version", 1).put("rules_version", 1)
            .put("rules", JSONArray().put(JSONObject().put("id", "x").put("feature", "demand").put("operator", "eval").put("threshold", 1).put("weight", 1)))
        assertNull(RemoteRuleEngine.evaluate(badFeature, input))
        assertNull(RemoteRuleEngine.evaluate(badOperator, input))
    }

    @Test fun rejectsUnboundedOrNonFiniteWeights() {
        val bad = JSONObject().put("schema_version", 1).put("rules_version", 1)
            .put("rules", JSONArray().put(JSONObject().put("id", "x").put("feature", "demand").put("operator", "gte").put("threshold", 0).put("weight", 1000000)))
        assertNull(RemoteRuleEngine.evaluate(bad, input))
    }

    @Test fun normalizedScoreIsClampedAndRejectsInvalidRange() {
        assertEquals(1.0, RemoteRuleEngine.normalizedScore(12.0, 0.0, 10.0)!!, 0.0)
        assertNull(RemoteRuleEngine.normalizedScore(1.0, 2.0, 2.0))
    }
}
