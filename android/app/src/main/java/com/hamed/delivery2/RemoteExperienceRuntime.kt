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
    val children: List<RemoteUiNode> = emptyList(),
    val spacingDp: Int = 8,
    val paddingDp: Int = 12,
    val value: Float = 0f,
    val valueText: String = "",
    val tone: String = "primary"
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

    private val nodeTypes = setOf("column", "row", "card", "text", "button", "spacer", "divider", "badge", "metric", "progress")
    private val variants = setOf("body", "title", "subtitle", "primary", "secondary")
    private val tones = setOf("primary", "positive", "warning", "muted")
    private val actions = setOf(
        "navigate", "back", "show_dashboard", "fit_route", "recenter_map",
        "zoom_in", "zoom_out", "diagnostic_self_check", "get_device_location", "get_device_time", "get_device_diagnostics", "start_wait_timer", "stop_wait_timer", "rollback_remote_experience"
    )

    fun parseAndValidate(json: JSONObject, hostVersionCode: Int): RemoteExperiencePackage? = runCatching {
        require(json.optInt("schema_version", -1) == SCHEMA_VERSION)
        val version = json.optInt("package_version", -1)
        val minimumHost = json.optInt("minimum_app_version_code", Int.MAX_VALUE)
        require(hostVersionCode >= minimumHost)
        val rawScreens = json.optJSONArray("screens") ?: JSONArray()
        val screens = (0 until rawScreens.length()).map { index ->
            val raw = rawScreens.getJSONObject(index)
            val rawComponents = raw.optJSONArray("components") ?: JSONArray()
            RemoteScreen(
                id = raw.optString("id"),
                title = raw.optString("title"),
                components = (0 until rawComponents.length()).map { parseNode(rawComponents.getJSONObject(it)) }
            )
        }
        validateModel(
            RemoteExperiencePackage(
                version = version,
                minimumHostVersionCode = minimumHost,
                entryScreen = json.optString("entry_screen"),
                replaceHome = json.optBoolean("replace_home", false),
                title = json.optString("title"),
                screens = screens
            )
        ) ?: error("Remote experience package failed validation")
    }.getOrNull()

    private fun parseNode(raw: JSONObject): RemoteUiNode {
        val children = raw.optJSONArray("children") ?: JSONArray()
        return RemoteUiNode(
            id = raw.optString("id"),
            type = raw.optString("type"),
            text = raw.optString("text"),
            action = raw.optString("action"),
            target = raw.optString("target"),
            variant = raw.optString("variant", "body"),
            children = (0 until children.length()).map { parseNode(children.getJSONObject(it)) },
            spacingDp = raw.optInt("spacing_dp", 8),
            paddingDp = raw.optInt("padding_dp", 12),
            value = raw.optDouble("value", 0.0).toFloat(),
            valueText = raw.optString("value_text"),
            tone = raw.optString("tone", "primary")
        )
    }

    /** Pure model validation is shared by the JSON loader and JVM unit tests. */
    fun validateModel(pkg: RemoteExperiencePackage): RemoteExperiencePackage? = runCatching {
        require(pkg.version > 0)
        require(pkg.minimumHostVersionCode > 0)
        require(pkg.title.isNotBlank() && pkg.title.length <= MAX_TEXT)
        require(pkg.screens.size in 1..MAX_SCREENS)
        val screenIds = pkg.screens.map { it.id }
        require(screenIds.all { it.isNotBlank() && it.length <= 64 })
        require(screenIds.toSet().size == screenIds.size)
        require(pkg.entryScreen in screenIds)

        val nodeIds = mutableSetOf<String>()
        var count = 0
        fun validateNodes(nodes: List<RemoteUiNode>, depth: Int) {
            require(depth <= MAX_DEPTH)
            nodes.forEach { node ->
                count++
                require(count <= MAX_NODES)
                require(node.id.isNotBlank() && node.id.length <= 64 && nodeIds.add(node.id))
                require(node.type in nodeTypes)
                require(node.variant in variants)
                require(node.tone in tones)
                require(node.spacingDp in 0..32 && node.paddingDp in 0..32)
                require(node.value.isFinite() && node.value in 0f..1f)
                require(node.text.length <= MAX_TEXT && node.valueText.length <= MAX_TEXT)
                if (node.type == "button") {
                    require(node.text.isNotBlank())
                    require(node.action in actions)
                    if (node.action == "navigate") require(node.target in screenIds)
                    else require(node.target.isBlank())
                    require(node.children.isEmpty())
                } else {
                    require(node.action.isBlank() && node.target.isBlank())
                    if (node.type == "text") require(node.text.isNotBlank() && node.children.isEmpty())
                    if (node.type in setOf("spacer", "divider", "badge", "metric", "progress")) require(node.children.isEmpty())
                    if (node.type == "badge" || node.type == "metric") require(node.text.isNotBlank())
                    validateNodes(node.children, depth + 1)
                }
            }
        }
        pkg.screens.forEach { screen ->
            require(screen.title.isNotBlank() && screen.title.length <= MAX_TEXT)
            validateNodes(screen.components, 1)
        }
        pkg
    }.getOrNull()

}
