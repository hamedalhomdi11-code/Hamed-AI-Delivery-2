package com.hamed.delivery2

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RemoteExperiencePolicyTest {
    private fun validPackage() = JSONObject(
        """
        {
          "schema_version":1,
          "package_version":2,
          "minimum_app_version_code":58,
          "title":"Hamed Remote",
          "entry_screen":"home",
          "replace_home":true,
          "screens":[
            {"id":"home","title":"الرئيسية","components":[
              {"id":"heading","type":"text","text":"مرحباً","variant":"title"},
              {"id":"open","type":"button","text":"التشخيص","action":"diagnostic_self_check"}
            ]}
          ]
        }
        """.trimIndent()
    )

    @Test fun acceptsSignedSchemaShapeAndMapsComponents() {
        val parsed = RemoteExperiencePolicy.parseAndValidate(validPackage(), 58)
        assertNotNull(parsed)
        assertEquals(2, parsed?.version)
        assertTrue(parsed?.replaceHome == true)
        assertEquals("diagnostic_self_check", parsed?.screens?.first()?.components?.last()?.action)
    }

    @Test fun rejectsUnsupportedNativeOrNetworkActions() {
        val json = validPackage()
        json.getJSONArray("screens").getJSONObject(0).getJSONArray("components")
            .getJSONObject(1).put("action", "execute_remote_code")
        assertNull(RemoteExperiencePolicy.parseAndValidate(json, 58))
    }

    @Test fun rejectsHostVersionMismatch() {
        assertNull(RemoteExperiencePolicy.parseAndValidate(validPackage(), 57))
    }

    @Test fun rejectsNavigationToUnknownScreen() {
        val json = validPackage()
        json.getJSONArray("screens").getJSONObject(0).getJSONArray("components")
            .getJSONObject(1).put("action", "navigate").put("target", "missing")
        assertNull(RemoteExperiencePolicy.parseAndValidate(json, 58))
    }

    @Test fun rejectsDuplicateComponentIds() {
        val json = validPackage()
        val components = json.getJSONArray("screens").getJSONObject(0).getJSONArray("components")
        components.getJSONObject(1).put("id", "heading")
        assertNull(RemoteExperiencePolicy.parseAndValidate(json, 58))
    }
}
