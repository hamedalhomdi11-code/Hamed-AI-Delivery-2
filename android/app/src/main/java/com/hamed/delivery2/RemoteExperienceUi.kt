package com.hamed.delivery2

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RemoteExperienceHost(
    experience: RemoteExperiencePackage,
    isStaged: Boolean,
    canRollback: Boolean,
    onActivate: () -> Unit,
    onRollback: () -> Unit,
    onHealthy: () -> Unit,
    onClose: () -> Unit,
    onCapability: (String) -> Unit
) {
    var currentScreen by remember(experience.version) { mutableStateOf(experience.entryScreen) }
    val screen = experience.screen(currentScreen) ?: experience.screen(experience.entryScreen)
    BackHandler(enabled = true) {
        if (currentScreen != experience.entryScreen) currentScreen = experience.entryScreen else onClose()
    }
    androidx.compose.runtime.LaunchedEffect(experience.version, isStaged) {
        if (!isStaged) {
            kotlinx.coroutines.delay(1500L)
            onHealthy()
        }
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(experience.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(screen?.title.orEmpty(), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                if (isStaged && experience.replaceHome) {
                    Button(onClick = onActivate) { Text("تفعيل الواجهة الجديدة") }
                }
                if (!isStaged && canRollback) {
                    OutlinedButton(onClick = onRollback) { Text("استعادة النسخة السابقة") }
                }
                OutlinedButton(onClick = onClose) { Text("إغلاق") }
            }
            screen?.components?.forEach { node ->
                RemoteExperienceNode(node, onNavigate = { currentScreen = it }, onCapability = onCapability)
            }
        }
    }
}

@Composable
private fun RemoteExperienceNode(
    node: RemoteUiNode,
    onNavigate: (String) -> Unit,
    onCapability: (String) -> Unit
) {
    when (node.type) {
        "column" -> Column(verticalArrangement = Arrangement.spacedBy(node.spacingDp.dp)) {
            node.children.forEach { RemoteExperienceNode(it, onNavigate, onCapability) }
        }
        "row" -> Row(horizontalArrangement = Arrangement.spacedBy(node.spacingDp.dp)) {
            node.children.forEach { RemoteExperienceNode(it, onNavigate, onCapability) }
        }
        "card" -> Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.fillMaxWidth().padding(node.paddingDp.dp), verticalArrangement = Arrangement.spacedBy(node.spacingDp.dp)) {
                node.children.forEach { RemoteExperienceNode(it, onNavigate, onCapability) }
            }
        }
        "text" -> Text(
            text = node.text,
            fontSize = when (node.variant) { "title" -> 22.sp; "subtitle" -> 16.sp; else -> 14.sp },
            fontWeight = if (node.variant == "title" || node.variant == "subtitle") FontWeight.Bold else FontWeight.Normal
        )
        "button" -> Button(
            onClick = {
                when (node.action) {
                    "navigate" -> onNavigate(node.target)
                    "back" -> onNavigate("")
                    else -> onCapability(node.action)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(node.text) }
        "badge" -> Surface(
            shape = RoundedCornerShape(50),
            color = when (node.tone) {
                "positive" -> MaterialTheme.colorScheme.tertiaryContainer
                "warning" -> MaterialTheme.colorScheme.errorContainer
                "muted" -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        ) { Text(node.text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 12.sp) }
        "metric" -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(node.text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(node.valueText.ifBlank { node.value.toString() }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        "progress" -> LinearProgressIndicator(progress = { node.value }, modifier = Modifier.fillMaxWidth())
        "divider" -> HorizontalDivider()
        "spacer" -> Spacer(Modifier.width(1.dp).height(node.spacingDp.dp))
    }
}
