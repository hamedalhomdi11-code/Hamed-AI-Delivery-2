package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteConfigClientTest {
    @Test fun remoteWorkflowsAreLimitedToKnownSafeActions() {
        val config=JSONObject().put("workflows",JSONArray()
            .put(JSONObject().put("id","fit").put("action","fit_route").put("label_ar","اعرض").put("label_en","Fit"))
            .put(JSONObject().put("id","bad").put("action","execute_shell").put("label_ar","خطر").put("label_en","Unsafe"))
            .put(JSONObject().put("id","dashboard").put("action","show_dashboard").put("label_ar","لوحة").put("label_en","Dashboard")))
        val workflows=RemoteConfigClient.workflows(config)
        assertEquals(2,workflows.size)
        assertEquals("fit_route",workflows[0].action)
        assertEquals("show_dashboard",workflows[1].action)
    }

    @Test fun duplicateWorkflowIdsAreIgnored() {
        val config=JSONObject().put("workflows",JSONArray()
            .put(JSONObject().put("id","same").put("action","fit_route").put("label_ar","أ").put("label_en","A"))
            .put(JSONObject().put("id","same").put("action","recenter_map").put("label_ar","ب").put("label_en","B")))
        assertEquals(1,RemoteConfigClient.workflows(config).size)
    }
}
