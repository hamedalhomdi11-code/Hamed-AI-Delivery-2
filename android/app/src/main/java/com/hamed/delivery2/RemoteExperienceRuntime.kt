package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject

/**
 * Declarative, allowlisted remote experience model.
 *
 * Remote packages describe UI and may invoke only capabilities already exposed by
 * this installed host. They never contain executable code, reflection targets,
 * arbitrary URLs, or Android permission grants.
 */
data class RemoteUiNode(
    val id: String,
    val type: String,
    val text: String = "",
    val action: String = "",
    val target: String = "",
    val variant: String = "body",
    val children: List<RemoteUiNode> = emptyList()
)

data class RemoteScreen(
    val id: String,
    val title: String,
    val components: List<RemoteUiNode>
)

data class RemoteExperiencePackage(
    val version: Int,
    val minimumHostVersionCode: Int,
    val entryScreen: String,
    val replaceHome: Boolean,
    val title: String,
    val screens: List<RemoteScreen>
) {
    fun screen(id: String): RemoteScreen? = screens.firstOrNull { it.id == id }
}

object RemoteExperiencePolicy {
    const val SCHEMA_VERSION = 1
    const val MAX_SCREENS = 12
    const val MAX_NODES = 200
    const val MAX_DEPTH = 8
    private const val MAX_TEXT = 240

    private val nodeTypes = setOf("column", "row", "card", "text", "button", "spacer")
    private val variants = setOf("body", "title", "subtitle", "primary", "secondary")
    private val actions = setOf(
        "navigate", "back", "show_dashboard", "fit_route", "recenter_map",
        "zoom_in", "zoom_out", "diagnostic_self_check"
    )

    fun parseAndValidate(json: JSONObject, hostVersionCode: Int): RemoteExperiencePackage? = runCatching {
        require(json.optInt("schema_version", -1) == SCHEMA_VERSION)
        val version = json.optInt("package_version", -1)
        require(version > 0)
        val minimumHost = json.optInt("minimum_app_version_code", Int.MAX_VALUE)
        require(hostVersionCode >= minimumHost)
        val title = json.optString("title").take(MAX_TEXT)
        require(title.isNotBlank())
        val entry = json.optString("entry_screen")
        require(entry.isNotBlank())
        val rawScreens = json.optJSONArray("screens") ?: JSONArray()
        require(rawScreens.length() in 1..MAX_SCREENS)

        var nodeCount = 0
        val ids = mutableSetOf<String>()
        fun parseNode(raw: JSONObject, depth: Int): RemoteUiNode {
            require(depth <= MAX_DEPTH)
            nodeCount++
            require(nodeCount <= MAX_NODES)
            val id = raw.optString("id").take(64)
            val type = raw.optString("type")
            require(id.isNotBlank() && ids.add(id))
            require(type in nodeTypes)
            val text = raw.optString("text").take(MAX_TEXT)
            val action = raw.optString("action")
            val target = raw.optString("target").take(64)
            val variant = raw.optString("variant", "body")
            require(variant in variants)
            if (type == "button") {
                require(action in actions)
                if (action == "navigate") require(target.isNotBlank())
            } else {
                require(action.isBlank())
                require(target.isBlank())
            }
            val rawChildren = raw.optJSONArray("children") ?: JSONArray()
            require(rawChildren.length() <= MAX_NODES)
            val children = (0 until rawChildren.length()).map { index ->
                parseNode(rawChildren.getJSONObject(index), depth + 1)
            }
            if (type == "text" || type == "button") require(text.isNotBlank())
            if (type == "spacer") require(children.isEmpty())
            return RemoteUiNode(id, type, text, action, target, variant, children)
        }

        val screens = (0 until rawScreens.length()).map { index ->
            val raw = rawScreens.getJSONObject(index)
            val id = raw.optString("id").take(64)
            require(id.isNotBlank() && screensIdUnique(id, rawScreens, index))
            val screenTitle = raw.optString("title").take(MAX_TEXT)
            require(screenTitle.isNotBlank())
            val rawComponents = raw.optJSONArray("components") ?: JSONArray()
            require(rawComponents.length() <= MAX_NODES)
            RemoteScreen(id, screenTitle, (0 until rawComponents.length()).map { child ->
                parseNode(rawComponents.getJSONObject(child), 1)
            })
        }
        val screenIds = screens.map { it.id }.toSet()
        require(entry in screenIds)
        fun checkTargets(nodes: List<RemoteUiNode>) {
            nodes.forEach { node ->
                if (node.action == "navigate") require(node.target in screenIds)
                checkTargets(node.children)
            }
        }
        screens.forEach { checkTargets(it.components) }
        RemoteExperiencePackage(
            version = version,
            minimumHostVersionCode = minimumHost,
            entryScreen = entry,
            replaceHome = json.optBoolean("replace_home", false),
            title = title,
            screens = screens
        )
    }.getOrNull()

    private fun screensIdUnique(id: String, screens: JSONArray, current: Int): Boolean {
        for (i in 0 until current) if (screens.optJSONObject(i)?.optString("id") == id) return false
        return true
    }
}
