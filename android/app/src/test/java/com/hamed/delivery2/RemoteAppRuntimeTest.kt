package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RemoteAppRuntimeTest {
    private fun validPackage(): JSONObject = JSONObject()
        .put("runtime_schema", RemoteAppRuntime.SCHEMA_VERSION)
        .put("version", 3)
        .put("start_screen", "home")
        .put("screens", JSONArray().put(
            JSONObject()
                .put("type", "screen")
                .put("id", "home")
                .put("children", JSONArray().put(
                    JSONObject()
                        .put("type", "column")
                        .put("id", "content")
                        .put("children", JSONArray().put(
                            JSONObject().put("type", "button").put("id", "open-map")
                                .put("text", "Open map").put("action", "open_map")
                        ))
                ))
        ))
        .put("workflows", JSONObject().put("open_map", JSONArray().put(
            JSONObject().put("capability", "ui.navigate")
                .put("arguments", JSONObject().put("screen_id", "map"))
        )))
        .put("screens", JSONArray()
            .put(JSONObject().put("type", "screen").put("id", "home")
                .put("children", JSONArray().put(JSONObject().put("type", "button").put("id", "open-map")
                    .put("text", "Open map").put("action", "open_map"))))
            .put(JSONObject().put("type", "screen").put("id", "map"))
        )

    @Test fun acceptsBoundedDeclarativeScreensAndKnownWorkflow() {
        val parsed = RemoteAppRuntime.parse(validPackage(), "sha256:test")
        assertTrue(parsed.isSuccess)
        assertEquals("home", parsed.getOrThrow().startScreen)
        assertEquals("ui.navigate", parsed.getOrThrow().workflows["open_map"]!!.single().capability)
    }

    @Test fun parsesEnglishScreenAndNodeLabels() {
        val json = validPackage()
        json.getJSONArray("screens").getJSONObject(0).put("text", "الرئيسية").put("text_en", "Home")
        json.getJSONArray("screens").getJSONObject(0).getJSONArray("children")
            .getJSONObject(0).put("text_en", "Open map")
        val parsed = RemoteAppRuntime.parse(json, "digest").getOrThrow()
        assertEquals("Home", parsed.screens["home"]!!.textEn)
        assertEquals("Open map", parsed.screens["home"]!!.children.single().textEn)
    }

    @Test fun acceptsExtendedVisualComponentsAndBoundedStyles() {
        val json = validPackage()
        val home = json.getJSONArray("screens").getJSONObject(0)
        home.getJSONArray("children").put(
            JSONObject().put("type", "badge").put("id", "status-badge")
                .put("text", "متصل").put("properties", JSONObject().put("tone", "positive"))
        )
        home.getJSONArray("children").put(
            JSONObject().put("type", "progress").put("id", "load-progress")
                .put("properties", JSONObject().put("value", 0.65))
        )
        home.getJSONArray("children").put(
            JSONObject().put("type", "metric").put("id", "orders-metric")
                .put("text", "الطلبات").put("properties", JSONObject().put("value", "12"))
        )
        assertTrue(RemoteAppRuntime.parse(json, "digest").isSuccess)
    }

    @Test fun rejectsUnknownCapabilities() {
        val json = validPackage()
        json.getJSONObject("workflows").put("open_map", JSONArray().put(
            JSONObject().put("capability", "run.arbitrary_code")
        ))
        assertTrue(RemoteAppRuntime.parse(json, "digest").isFailure)
    }

    @Test fun acceptsRemoteHotspotAndNavigationWorkflowsWithRequiredIds() {
        val json = validPackage()
        json.getJSONObject("workflows").put("preview-destination", JSONArray().put(
            JSONObject().put("capability", "navigation.preview_route")
                .put("arguments", JSONObject().put("destination_id", "cluster-123"))
        ))
        json.getJSONArray("screens").getJSONObject(0).getJSONArray("children")
            .put(JSONObject().put("type", "button").put("id", "preview-destination-button")
                .put("text", "Preview").put("action", "preview-destination"))
        assertTrue(RemoteAppRuntime.parse(json, "digest").isSuccess)

        val steps = JSONArray().put(
            JSONObject().put("capability", "hotspots.select")
                .put("arguments", JSONObject().put("cluster_id", "cluster-123"))
        )
        assertTrue(RemoteAppRuntime.parseWorkflowSteps(steps).isSuccess)
    }

    @Test fun acceptsSelectedHotspotNavigationWithoutDynamicIds() {
        val steps = JSONArray().put(JSONObject().put("capability", "navigation.preview_selected"))
        assertTrue(RemoteAppRuntime.parseWorkflowSteps(steps).isSuccess)
    }

    @Test fun rejectsMissingRequiredArguments() {
        val json = validPackage()
        json.getJSONObject("workflows").put("open_map", JSONArray().put(
            JSONObject().put("capability", "ui.navigate").put("arguments", JSONObject())
        ))
        assertTrue(RemoteAppRuntime.parse(json, "digest").isFailure)
    }

    @Test fun rejectsNavigationToUndeclaredScreen() {
        val json = validPackage()
        json.getJSONObject("workflows").getJSONArray("open_map").getJSONObject(0)
            .getJSONObject("arguments").put("screen_id", "not-declared")
        assertTrue(RemoteAppRuntime.parse(json, "digest").isFailure)
    }

    @Test fun rejectsUnsafeMapAndProgressStyleValues() {
        val badZoom = validPackage()
        badZoom.getJSONArray("screens").getJSONObject(0)
            .put("properties", JSONObject().put("map_zoom", 99))
        assertTrue(RemoteAppRuntime.parse(badZoom, "digest").isFailure)

        val badProgress = validPackage()
        badProgress.getJSONArray("screens").getJSONObject(0).getJSONArray("children")
            .put(JSONObject().put("type", "progress").put("id", "bad-progress")
                .put("properties", JSONObject().put("value", 4.0)))
        assertTrue(RemoteAppRuntime.parse(badProgress, "digest").isFailure)
    }

    @Test fun rejectsOutOfRangeMapZoom() {
        val json = validPackage()
        json.getJSONObject("workflows").put("open_map", JSONArray().put(
            JSONObject().put("capability", "map.set_zoom")
                .put("arguments", JSONObject().put("zoom", 99))
        ))
        assertTrue(RemoteAppRuntime.parse(json, "digest").isFailure)
    }

    @Test fun capabilityRegistryDistinguishesComposableAndBridgeActions() {
        val registry = RemoteAppRuntime.capabilityRegistry()
        val entries = (0 until registry.length()).map { registry.getJSONObject(it) }
        val routePreview = entries.first { it.getString("id") == "navigation.preview_route" }
        val zoom = entries.first { it.getString("id") == "map.zoom_in" }
        assertTrue(routePreview.getBoolean("remote_composable"))
        assertFalse(routePreview.getBoolean("bridge_command"))
        assertTrue(zoom.getBoolean("bridge_command"))
    }

    @Test fun workflowExecutionStopsAtFirstFailedCapability() {
        val parsed = RemoteAppRuntime.parse(validPackage(), "digest").getOrThrow()
        val calls = mutableListOf<String>()
        val result = RemoteAppRuntime.executeWorkflow(parsed, "open_map") { capability, _ ->
            calls += capability
            false
        }
        assertFalse(result.success)
        assertEquals(0, result.completedSteps)
        assertEquals(0, result.failedStep)
        assertEquals(listOf("ui.navigate"), calls)
    }

    @Test fun workflowExecutionReportsAllCompletedSteps() {
        val parsed = RemoteAppRuntime.parse(validPackage(), "digest").getOrThrow()
        val result = RemoteAppRuntime.executeWorkflow(parsed, "open_map") { _, _ -> true }
        assertTrue(result.success)
        assertEquals(1, result.completedSteps)
        assertNull(result.failedStep)
    }

    @Test fun rejectsButtonsWithoutWorkflowAndUnknownProperties() {
        val json = validPackage()
        json.getJSONArray("screens").getJSONObject(0).getJSONArray("children")
            .getJSONObject(0).put("action", "missing_workflow")
        assertTrue(RemoteAppRuntime.parse(json, "digest").isFailure)

        val invalidStyle = validPackage()
        invalidStyle.getJSONArray("screens").getJSONObject(0)
            .put("properties", JSONObject().put("arbitrary_code", "bad"))
        assertTrue(RemoteAppRuntime.parse(invalidStyle, "digest").isFailure)
    }
}
