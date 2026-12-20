package com.hamed.delivery2

import org.junit.Assert.*
import org.junit.Test

class RemoteExperiencePolicyTest {
    private fun validPackage() = RemoteExperiencePackage(
        version = 2,
        minimumHostVersionCode = 58,
        entryScreen = "home",
        replaceHome = true,
        title = "Hamed Remote",
        screens = listOf(
            RemoteScreen(
                id = "home",
                title = "الرئيسية",
                components = listOf(
                    RemoteUiNode("heading", "text", text = "مرحباً", variant = "title"),
                    RemoteUiNode("open", "button", text = "التشخيص", action = "diagnostic_self_check")
                )
            )
        )
    )

    @Test fun acceptsValidDeclarativeExperience() {
        val parsed = RemoteExperiencePolicy.validateModel(validPackage())
        assertNotNull(parsed)
        assertEquals(2, parsed?.version)
        assertTrue(parsed?.replaceHome == true)
    }

    @Test fun rejectsUnsupportedNativeOrNetworkActions() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("danger", "button", text = "run", action = "execute_remote_code")
            ))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsNavigationToUnknownScreen() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("open", "button", text = "open", action = "navigate", target = "missing")
            ))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsDuplicateComponentIds() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("same", "text", text = "one"),
                RemoteUiNode("same", "text", text = "two")
            ))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsExcessiveTreeDepth() {
        var node = RemoteUiNode("leaf", "text", text = "leaf")
        for (i in 1..RemoteExperiencePolicy.MAX_DEPTH) {
            node = RemoteUiNode("node-$i", "column", children = listOf(node))
        }
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(node))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun acceptsOnlyDeclaredHostCapabilities() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("loc", "button", text = "location", action = "get_device_location"),
                RemoteUiNode("time", "button", text = "time", action = "get_device_time")
            ))
        ))
        assertNotNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsUnknownButtonCapability() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("unknown", "button", text = "unknown", action = "install_native_apk")
            ))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun acceptsRemoteWaitTimerCapabilities() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("start", "button", text = "start timer", action = "start_wait_timer"),
                RemoteUiNode("stop", "button", text = "stop timer", action = "stop_wait_timer")
            ))
        ))
        assertNotNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun acceptsSafeRollbackCapability() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("rollback", "button", text = "restore", action = "rollback_remote_experience")
            ))
        ))
        assertNotNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun acceptsSafeProgressAndMetricComponents() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("progress", "progress", value = 0.7f),
                RemoteUiNode("metric", "metric", text = "Battery", valueText = "88%")
            ))
        ))
        assertNotNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsOutOfRangeProgressValues() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first().copy(components = listOf(
                RemoteUiNode("progress", "progress", value = 1.5f)
            ))
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }

    @Test fun rejectsDuplicateScreenIds() {
        val pkg = validPackage().copy(screens = listOf(
            validPackage().screens.first(),
            validPackage().screens.first()
        ))
        assertNull(RemoteExperiencePolicy.validateModel(pkg))
    }
}
