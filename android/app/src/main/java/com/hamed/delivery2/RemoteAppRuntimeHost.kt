package com.hamed.delivery2

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Compose renderer for the bounded RemoteAppRuntime tree.
 *
 * The renderer owns layout and navigation. Device operations are delegated to the
 * host capability dispatcher; map and hotspot components are supplied by the host
 * as native slots so a remote package cannot construct arbitrary Android views.
 */
@Composable
fun RemoteAppRuntimeHost(
    packageData: RemoteAppRuntime.ScreenPackage,
    onCapability: (String, JSONObject) -> Boolean,
    mapContent: @Composable (JSONObject) -> Unit,
    hotspotContent: @Composable () -> Unit,
    onClose: () -> Unit,
    arabic: Boolean = true,
    isStaged: Boolean = false,
    canRollback: Boolean = false,
    onActivate: () -> Unit = {},
    onRollback: () -> Unit = {},
    onHealthy: () -> Unit = {}
) {
    var currentScreen by remember(packageData.version, packageData.sourceDigest) {
        mutableStateOf(packageData.startScreen)
    }
    val screen = packageData.screens[currentScreen] ?: packageData.screens[packageData.startScreen]
    BackHandler(enabled = true) {
        if (currentScreen != packageData.startScreen) currentScreen = packageData.startScreen else onClose()
    }
    LaunchedEffect(packageData.version, packageData.sourceDigest, isStaged) {
        if (!isStaged) {
            kotlinx.coroutines.delay(1500L)
            onHealthy()
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text((if (arabic) screen?.text else screen?.textEn) ?: screen?.text ?: currentScreen, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (isStaged) Button(onClick = onActivate) { Text(if (arabic) "تفعيل" else "Activate") }
                if (!isStaged && canRollback) OutlinedButton(onClick = onRollback) { Text(if (arabic) "استرجاع" else "Rollback") }
                OutlinedButton(onClick = onClose) { Text(if (arabic) "إغلاق" else "Close") }
            }
            screen?.children?.forEach { node ->
                RemoteRuntimeNode(
                    node = node,
                    mapContent = mapContent,
                    hotspotContent = hotspotContent,
                    arabic = arabic,
                    onWorkflow = { workflowId ->
                        RemoteAppRuntime.executeWorkflow(packageData, workflowId) { capability, arguments ->
                            if (capability == "ui.navigate") {
                                val target = arguments.optString("screen_id")
                                if (packageData.screens.containsKey(target)) {
                                    currentScreen = target
                                    true
                                } else false
                            } else onCapability(capability, arguments)
                        }.success
                    }
                )
            }
        }
    }
}

@Composable
private fun RemoteRuntimeNode(
    node: RemoteAppRuntime.UiNode,
    mapContent: @Composable (JSONObject) -> Unit,
    hotspotContent: @Composable () -> Unit,
    arabic: Boolean,
    onWorkflow: (String) -> Unit
) {
    val props = node.properties
    val displayText = (if (arabic) node.text else node.textEn) ?: node.text.orEmpty()
    val gap = props.optInt("gap", 8).coerceIn(0, 48).dp
    val padding = props.optInt("padding", 12).coerceIn(0, 48).dp
    when (node.type) {
        RemoteAppRuntime.NodeType.SCREEN,
        RemoteAppRuntime.NodeType.COLUMN -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            node.children.forEach { RemoteRuntimeNode(it, mapContent, hotspotContent, arabic, onWorkflow) }
        }
        RemoteAppRuntime.NodeType.ROW -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            node.children.forEach { child ->
                val weight = child.properties.optDouble("weight", 1.0).coerceIn(0.1, 10.0).toFloat()
                Box(modifier = Modifier.weight(weight)) {
                    RemoteRuntimeNode(child, mapContent, hotspotContent, arabic, onWorkflow)
                }
            }
        }
        RemoteAppRuntime.NodeType.CARD -> Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(props.optInt("corner_radius", 18).coerceIn(0, 40).dp),
            colors = CardDefaults.cardColors(containerColor = remoteRuntimeColor(props.optString("background"), MaterialTheme.colorScheme.surface))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(padding),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                node.children.forEach { RemoteRuntimeNode(it, mapContent, hotspotContent, arabic, onWorkflow) }
            }
        }
        RemoteAppRuntime.NodeType.TEXT -> Text(
            text = displayText,
            modifier = Modifier.fillMaxWidth(),
            fontSize = props.optDouble("text_size", 16.0).coerceIn(8.0, 48.0).sp,
            color = remoteRuntimeColor(props.optString("text_color"), MaterialTheme.colorScheme.onSurface)
        )
        RemoteAppRuntime.NodeType.BUTTON -> Button(
            onClick = { node.action?.let(onWorkflow) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(node.text.orEmpty()) }
        RemoteAppRuntime.NodeType.MAP -> Box(
            modifier = Modifier.fillMaxWidth().height(
                props.optInt("map_height", 240).coerceIn(120, 720).dp
            )
        ) { mapContent(props) }
        RemoteAppRuntime.NodeType.CLUSTER_LIST -> Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) { hotspotContent() }
        RemoteAppRuntime.NodeType.SPACER -> Spacer(
            modifier = Modifier.fillMaxWidth().height(props.optInt("height", 12).coerceIn(0, 240).dp)
        )
        RemoteAppRuntime.NodeType.BADGE -> Surface(
            shape = RoundedCornerShape(50),
            color = when (props.optString("tone")) {
                "positive" -> MaterialTheme.colorScheme.tertiaryContainer
                "warning" -> MaterialTheme.colorScheme.errorContainer
                "muted" -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        ) { Text(displayText, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 12.sp) }
        RemoteAppRuntime.NodeType.METRIC -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(displayText, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(props.optString("value", "—"), fontSize = 22.sp, color = remoteRuntimeColor(props.optString("text_color"), MaterialTheme.colorScheme.onSurface))
        }
        RemoteAppRuntime.NodeType.PROGRESS -> LinearProgressIndicator(
            progress = { props.optDouble("value", 0.0).coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth()
        )
        RemoteAppRuntime.NodeType.DIVIDER -> HorizontalDivider()
    }
}
 
private fun remoteRuntimeColor(raw: String?, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrDefault(fallback)
