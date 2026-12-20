package com.hamed.delivery2

import org.json.JSONArray
import org.json.JSONObject

/**
 * Remote app runtime v1.
 *
 * Remote packages are declarative data, never downloaded executable code. The host
 * interprets bounded screen trees and workflows through an explicit capability
 * registry. This makes layouts and supported workflows replaceable without an APK.
 */
object RemoteAppRuntime {
    const val SCHEMA_VERSION = 1
    private const val MAX_NODES = 250
    private const val MAX_DEPTH = 12
    private const val MAX_WORKFLOW_STEPS = 40
    private const val MAX_TEXT = 2_000

    enum class NodeType { SCREEN, COLUMN, ROW, TEXT, BUTTON, MAP, CLUSTER_LIST, SPACER, CARD, BADGE, METRIC, PROGRESS, DIVIDER }

    data class UiNode(
        val type: NodeType,
        val id: String,
        val text: String?,
        val textEn: String?,
        val action: String?,
        val properties: JSONObject,
        val children: List<UiNode>
    )

    data class WorkflowStep(val capability: String, val arguments: JSONObject)
    data class ScreenPackage(
        val version: Int,
        val startScreen: String,
        val screens: Map<String, UiNode>,
        val workflows: Map<String, List<WorkflowStep>>,
        val sourceDigest: String
    )

    data class ValidationError(val path: String, val reason: String)

    /**
     * Capability IDs are stable host APIs. A package may compose them but cannot
     * invent a capability or pass arbitrary code/URLs/intent targets to the host.
     */
    private data class CapabilitySpec(val allowed: Set<String>, val required: Set<String> = emptySet())

    private val capabilityArguments = mapOf(
        "ui.navigate" to CapabilitySpec(setOf("screen_id"), setOf("screen_id")),
        "map.zoom_in" to CapabilitySpec(emptySet()),
        "map.zoom_out" to CapabilitySpec(emptySet()),
        "map.recenter" to CapabilitySpec(emptySet()),
        "map.fit_route" to CapabilitySpec(emptySet()),
        "map.set_zoom" to CapabilitySpec(setOf("zoom"), setOf("zoom")),
        "navigation.preview_route" to CapabilitySpec(setOf("destination_id"), setOf("destination_id")),
        "navigation.start_route" to CapabilitySpec(setOf("destination_id"), setOf("destination_id")),
        "navigation.preview_selected" to CapabilitySpec(emptySet()),
        "navigation.start_selected" to CapabilitySpec(emptySet()),
        "hotspots.refresh" to CapabilitySpec(emptySet()),
        "hotspots.select" to CapabilitySpec(setOf("cluster_id"), setOf("cluster_id")),
        "dashboard.open" to CapabilitySpec(emptySet()),
        "wait_timer.start" to CapabilitySpec(emptySet()),
        "wait_timer.stop" to CapabilitySpec(emptySet()),
        "experience.rollback" to CapabilitySpec(emptySet())
    )

    fun parseWorkflowSteps(stepsJson: JSONArray): Result<List<WorkflowStep>> = runCatching {
        require(stepsJson.length() in 1..MAX_WORKFLOW_STEPS) { "Workflow must contain 1..$MAX_WORKFLOW_STEPS steps" }
        (0 until stepsJson.length()).map { index ->
            val step = stepsJson.getJSONObject(index)
            val capability = step.getString("capability")
            val spec = capabilityArguments[capability] ?: error("Unknown capability: $capability")
            val args = step.optJSONObject("arguments") ?: JSONObject()
            val argKeys = args.keys().asSequence().toSet()
            require(argKeys.all { it in spec.allowed }) { "Unsupported arguments for $capability" }
            require(spec.required.all { args.has(it) && args.optString(it).isNotBlank() }) {
                "Missing required arguments for $capability"
            }
            require(argKeys.all { key -> args.optString(key).length <= 160 }) {
                "Invalid capability argument"
            }
            if (capability == "map.set_zoom") {
                val zoom = args.optDouble("zoom", Double.NaN)
                require(zoom.isFinite() && zoom in 3.0..20.5) { "Map zoom must be between 3 and 20.5" }
            }
            WorkflowStep(capability, JSONObject(args.toString()))
        }
    }

    fun parse(packageJson: JSONObject, digest: String): Result<ScreenPackage> = runCatching {
        require(packageJson.optInt("runtime_schema", -1) == SCHEMA_VERSION) { "Unsupported runtime schema" }
        val version = packageJson.optInt("version", -1)
        require(version > 0) { "Package version must be positive" }
        val screenArray = packageJson.optJSONArray("screens") ?: error("screens is required")
        require(screenArray.length() in 1..24) { "A package must contain 1..24 screens" }
        val screens = linkedMapOf<String, UiNode>()
        var count = 0
        for (i in 0 until screenArray.length()) {
            val screen = screenArray.getJSONObject(i)
            val id = screen.getString("id")
            require(validId(id) && !screens.containsKey(id)) { "Invalid or duplicate screen id" }
            val root = parseNode(screen, "screens[$i]", 0) { count++; require(count <= MAX_NODES) { "Package exceeds maximum UI node count" } }
            require(root.type == NodeType.SCREEN) { "Each screen root must be screen" }
            screens[id] = root
        }
        val start = packageJson.getString("start_screen")
        require(screens.containsKey(start)) { "start_screen does not exist" }

        val workflowObject = packageJson.optJSONObject("workflows") ?: JSONObject()
        require(workflowObject.length() <= 80) { "Too many workflows" }
        val workflows = linkedMapOf<String, List<WorkflowStep>>()
        val keys = workflowObject.keys()
        while (keys.hasNext()) {
            val id = keys.next()
            require(validId(id)) { "Invalid workflow id" }
            val stepsJson = workflowObject.getJSONArray(id)
            require(stepsJson.length() in 1..MAX_WORKFLOW_STEPS) { "Invalid workflow step count" }
            val steps = parseWorkflowSteps(stepsJson).getOrThrow()
            workflows[id] = steps
        }
        validateActions(screens.values, workflows)
        workflows.values.flatten().forEach { step ->
            if (step.capability == "ui.navigate") {
                require(screens.containsKey(step.arguments.getString("screen_id"))) {
                    "Workflow navigates to an unknown screen"
                }
            }
        }
        ScreenPackage(version, start, screens, workflows, digest)
    }

    private fun parseNode(
        json: JSONObject,
        path: String,
        depth: Int,
        countNode: () -> Unit
    ): UiNode {
        require(depth <= MAX_DEPTH) { "$path exceeds maximum nesting depth" }
        countNode()
        val type = runCatching { NodeType.valueOf(json.getString("type").uppercase()) }
            .getOrElse { error("$path has unsupported node type") }
        val id = json.optString("id", "")
        require(validId(id)) { "$path has invalid node id" }
        val text = if (json.has("text")) json.getString("text") else null
        val textEn = if (json.has("text_en")) json.getString("text_en") else null
        require(text == null || text.length <= MAX_TEXT) { "$path text is too long" }
        require(textEn == null || textEn.length <= MAX_TEXT) { "$path English text is too long" }
        val action = json.optString("action").takeIf { it.isNotBlank() }
        if (type == NodeType.BUTTON) require(action != null) { "$path button requires workflow action" }
        if (action != null) require(validId(action)) { "$path has invalid action id" }
        val properties = json.optJSONObject("properties") ?: JSONObject()
        val allowedProperties = setOf(
            "weight", "height", "width", "padding", "gap", "background",
            "text_size", "text_color", "corner_radius", "map_height", "map_zoom", "value", "tone"
        )
        val propertyKeys = properties.keys().asSequence().toSet()
        require(propertyKeys.all { it in allowedProperties }) { "$path has unsupported style property" }
        for (key in propertyKeys) {
            val value = properties.get(key)
            if (value is Number) require(value.toDouble().isFinite() && value.toDouble() in -1000.0..1000.0) {
                "$path has invalid numeric style value"
            }
            if (value is String) require(value.length <= 64) { "$path has oversized style value" }
            if (key == "map_zoom") require(value is Number && value.toDouble() in 3.0..20.5) {
                "$path map_zoom must be between 3 and 20.5"
            }
            if (key == "map_height") require(value is Number && value.toDouble() in 120.0..720.0) {
                "$path map_height must be between 120 and 720"
            }
            if (type == NodeType.PROGRESS && key == "value") require(value is Number && value.toDouble() in 0.0..1.0) {
                "$path progress value must be between 0 and 1"
            }
        }
        val childrenJson = json.optJSONArray("children") ?: JSONArray()
        require(childrenJson.length() <= MAX_NODES) { "$path has too many children" }
        require(type in setOf(NodeType.SCREEN, NodeType.COLUMN, NodeType.ROW, NodeType.CARD) ||
            childrenJson.length() == 0) { "$path node type cannot contain children" }
        val children = (0 until childrenJson.length()).map { index ->
            parseNode(childrenJson.getJSONObject(index), "$path.children[$index]", depth + 1, countNode)
        }
        return UiNode(type, id, text, textEn, action, JSONObject(properties.toString()), children)
    }

    private fun validateActions(screens: Collection<UiNode>, workflows: Map<String, List<WorkflowStep>>) {
        fun visit(node: UiNode) {
            if (node.action != null) require(workflows.containsKey(node.action)) {
                "Button references missing workflow: ${node.action}"
            }
            node.children.forEach(::visit)
        }
        screens.forEach(::visit)
    }

    private fun validId(value: String): Boolean =
        value.matches(Regex("[A-Za-z][A-Za-z0-9_.-]{0,47}"))

    /** Resolves a workflow only after validation; callers dispatch each step via host APIs. */
    fun workflow(packageData: ScreenPackage, id: String): List<WorkflowStep>? =
        packageData.workflows[id]?.map { WorkflowStep(it.capability, JSONObject(it.arguments.toString())) }

    data class WorkflowExecutionResult(
        val completedSteps: Int,
        val failedStep: Int?,
        val failedCapability: String?
    ) {
        val success: Boolean get() = failedStep == null
    }

    /**
     * Executes only a previously parsed workflow. The host supplies the dispatcher;
     * execution stops on the first rejected capability and reports the exact step.
     */
    fun executeWorkflow(
        packageData: ScreenPackage,
        workflowId: String,
        dispatch: (String, JSONObject) -> Boolean
    ): WorkflowExecutionResult {
        val steps = workflow(packageData, workflowId)
            ?: return WorkflowExecutionResult(0, 0, null)
        var completed = 0
        steps.forEachIndexed { index, step ->
            val accepted = runCatching {
                dispatch(step.capability, JSONObject(step.arguments.toString()))
            }.getOrDefault(false)
            if (!accepted) return WorkflowExecutionResult(completed, index, step.capability)
            completed++
        }
        return WorkflowExecutionResult(completed, null, null)
    }

    /** Stable registry exposed to the bridge so authoring tools can discover host features. */
    fun capabilityRegistry(): JSONArray = JSONArray().apply {
        val bridgeCapabilities = setOf(
            "map.zoom_in", "map.zoom_out", "map.recenter", "map.fit_route", "map.set_zoom",
            "hotspots.refresh", "hotspots.select", "dashboard.open", "wait_timer.start", "wait_timer.stop"
        )
        capabilityArguments.forEach { (id, spec) ->
            put(JSONObject()
                .put("id", id)
                .put("arguments", JSONArray(spec.allowed.sorted()))
                .put("required_arguments", JSONArray(spec.required.sorted()))
                .put("remote_composable", true)
                .put("bridge_command", id in bridgeCapabilities))
        }
    }
}
