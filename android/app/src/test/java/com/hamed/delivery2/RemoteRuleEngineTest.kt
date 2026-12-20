package com.hamed.delivery2

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RemoteRuleEngineTest {
    private val input = RemoteScoreInput(
        distanceMeters = 800.0, demand = 0.9, popularity = 0.8,
        variety = 0.7, accessibility = 0.9, timeFit = 0.95, restaurantCount = 14.0
    )

    @Test fun appliesRemoteRulesDeterministically() {
        val rules = JSONObject("""{
          "schema_version":1,"rules_version":4,"rules":[
            {"id":"demand-high","feature":"demand","operator":"gte","threshold":0.8,"weight":30},
            {"id":"nearby","feature":"distance_meters","operator":"lte","threshold":1000,"weight":20},
            {"id":"variety","feature":"variety","operator":"gte","threshold":0.8,"weight":10}
          ]}""")
        val result = RemoteRuleEngine.evaluate(rules, input)
        assertNotNull(result)
        assertEquals(50.0, result!!.score, 0.0)
        assertEquals(listOf("demand-high", "nearby"), result.matchedRules)
        assertEquals(4, result.rulesVersion)
    }

    @Test fun rejectsUnknownFeaturesAndOperators() {
        val badFeature = JSONObject("""{"schema_version":1,"rules_version":1,"rules":[{"id":"x","feature":"arbitrary_code","operator":"gte","threshold":1,"weight":1}]}""")
        val badOperator = JSONObject("""{"schema_version":1,"rules_version":1,"rules":[{"id":"x","feature":"demand","operator":"eval","threshold":1,"weight":1}]}""")
        assertNull(RemoteRuleEngine.evaluate(badFeature, input))
        assertNull(RemoteRuleEngine.evaluate(badOperator, input))
    }

    @Test fun rejectsUnboundedOrNonFiniteWeights() {
        val bad = JSONObject("""{"schema_version":1,"rules_version":1,"rules":[{"id":"x","feature":"demand","operator":"gte","threshold":0,"weight":1000000}]}""")
        assertNull(RemoteRuleEngine.evaluate(bad, input))
    }

    @Test fun normalizedScoreIsClampedAndRejectsInvalidRange() {
        assertEquals(1.0, RemoteRuleEngine.normalizedScore(12.0, 0.0, 10.0)!!, 0.0)
        assertNull(RemoteRuleEngine.normalizedScore(1.0, 2.0, 2.0))
    }
}
