package com.skydive.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.core.AiModelSpec
import com.skydive.ai.core.ApiProtocol
import com.skydive.ai.core.ApiProviderConfig
import com.skydive.ai.core.ModelCapability
import com.skydive.ai.core.ProviderPresetKind
import com.skydive.ai.core.RoutingStrategy
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.components.GlassCard
import com.skydive.ai.ui.components.GradientActionButton
import com.skydive.ai.ui.components.ScreenListPadding
import com.skydive.ai.ui.components.SectionHeader
import com.skydive.ai.ui.components.SmallTag
import com.skydive.ai.ui.components.StatusPill
import com.skydive.ai.ui.theme.SkyColors

@Composable
fun VaultScreen(vm: SkyDiveViewModel) {
    val providers by vm.providers.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val testingId by vm.testingProviderId.collectAsStateWithLifecycle()

    var editingProvider by remember { mutableStateOf<ApiProviderConfig?>(null) }
    var showAddCatalog by remember { mutableStateOf(false) }
    var addingModelFor by remember { mutableStateOf<ApiProviderConfig?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenListPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "API Vault",
                subtitle = "Keys encrypted with Android Keystore AES-256",
                trailing = {
                    GradientActionButton(
                        text = "Add API",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddCatalog = true }
                    )
                }
            )
        }

        // Smart Routing Strategy Selector
        item {
            GlassCard(borderColor = SkyColors.Cyan.copy(alpha = 0.45f)) {
                Text("AI Mission Router Strategy", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(settings.routingStrategy.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoutingStrategy.entries.forEach { strat ->
                        val selected = settings.routingStrategy == strat
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (selected) SkyColors.Cyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable { vm.setRoutingStrategy(strat) }
                        ) {
                            Text(
                                text = strat.label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) SkyColors.Cyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Provider Cards
        items(providers, key = { it.id }) { p ->
            val masked = vm.getMaskedKey(p.id)
            val isTesting = testingId == p.id
            val isReady = p.enabled && (!p.requiresApiKey || p.hasApiKey)
            GlassCard(
                borderColor = if (isReady) SkyColors.Emerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                text = when {
                                    !p.enabled -> "OFF"
                                    p.hasApiKey -> "KEY READY"
                                    !p.requiresApiKey -> "LOCAL"
                                    else -> "NO KEY"
                                },
                                color = when {
                                    !p.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isReady -> SkyColors.Emerald
                                    else -> SkyColors.Amber
                                }
                            )
                        }
                        Text(p.baseUrl, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (masked.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = SkyColors.Emerald, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(masked, fontSize = 11.sp, color = SkyColors.Emerald)
                            }
                        }
                    }
                    Switch(
                        checked = p.enabled,
                        onCheckedChange = { vm.saveProvider(p.copy(enabled = it), null) }
                    )
                }

                if (!p.lastTestStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${p.lastTestStatus}${p.lastLatencyMs?.let { " • ${it}ms" }.orEmpty()}",
                        fontSize = 11.sp,
                        color = if (p.lastTestStatus.startsWith("Connected") || p.lastTestStatus.startsWith("Synced")) SkyColors.Emerald else SkyColors.Coral
                    )
                }

                Spacer(Modifier.height(8.dp))
                // Model chips (tap to pin manually or toggle)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    p.models.take(8).forEach { m ->
                        val isPinned = settings.routingStrategy == RoutingStrategy.MANUAL &&
                            settings.manualProviderId == p.id && settings.manualModelId == m.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPinned) SkyColors.Cyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isPinned) SkyColors.Cyan else if (m.enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.clickable { vm.pinManualModel(p.id, m.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isPinned) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SkyColors.Cyan, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(m.displayName, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.clickable { addingModelFor = p }
                    ) {
                        Text("+ Model", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontSize = 11.sp, color = SkyColors.Cyan, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { editingProvider = p },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(if (p.hasApiKey) Icons.Rounded.Edit else Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (p.hasApiKey) "Edit" else "Add Key", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { vm.testProvider(p) },
                        enabled = !isTesting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Test", fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = { vm.fetchProviderModels(p) },
                        enabled = !isTesting
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync Models", tint = SkyColors.Cyan)
                    }
                    IconButton(onClick = { vm.deleteProvider(p.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = SkyColors.Coral)
                    }
                }
            }
        }
    }

    // Add Provider Catalog Dialog
    if (showAddCatalog) {
        AlertDialog(
            onDismissRequest = { showAddCatalog = false },
            title = { Text("Add AI Provider / API") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(340.dp)) {
                    items(ProviderPresetKind.entries) { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.addPresetProvider(preset)
                                    showAddCatalog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.displayName, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(preset.defaultBaseUrl, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SmallTag(preset.protocol.label.substringBefore(" "), tint = SkyColors.Cyan)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddCatalog = false }) { Text("Close") }
            }
        )
    }

    // Edit Provider & Secret Key Dialog
    editingProvider?.let { prov ->
        var name by remember(prov.id) { mutableStateOf(prov.name) }
        var baseUrl by remember(prov.id) { mutableStateOf(prov.baseUrl) }
        var apiKeyInput by remember(prov.id) { mutableStateOf("") }
        var reveal by remember(prov.id) { mutableStateOf(false) }
        var protocol by remember(prov.id) { mutableStateOf(prov.protocol) }
        var reqKey by remember(prov.id) { mutableStateOf(prov.requiresApiKey) }

        AlertDialog(
            onDismissRequest = { editingProvider = null },
            title = { Text("Configure ${prov.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Provider Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(if (prov.hasApiKey) "Replace API Key (leave blank to keep)" else "API Key (${prov.preset.docsHint})") },
                        singleLine = true,
                        visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "Hide" else "Show", fontSize = 11.sp) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ApiProtocol.entries.forEach { proto ->
                            val sel = protocol == proto
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { protocol = proto }
                            ) {
                                Text(proto.label.substringBefore(" "), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontSize = 10.sp)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Requires API key", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = reqKey, onCheckedChange = { reqKey = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = prov.copy(
                        name = name.trim().ifBlank { prov.name },
                        baseUrl = baseUrl.trim().ifBlank { prov.baseUrl },
                        protocol = protocol,
                        requiresApiKey = reqKey
                    )
                    vm.saveProvider(updated, if (apiKeyInput.isNotBlank()) apiKeyInput else null)
                    editingProvider = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingProvider = null }) { Text("Cancel") }
            }
        )
    }

    // Add Custom Model Dialog
    addingModelFor?.let { prov ->
        var modelId by remember { mutableStateOf("") }
        var displayName by remember { mutableStateOf("") }
        var intel by remember { mutableStateOf("82") }
        var speed by remember { mutableStateOf("85") }
        var selectedCaps by remember { mutableStateOf(setOf(ModelCapability.CHAT, ModelCapability.TOOLS)) }

        AlertDialog(
            onDismissRequest = { addingModelFor = null },
            title = { Text("Add Model to ${prov.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text("Model ID (e.g. gpt-4.1-mini)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = intel, onValueChange = { intel = it.filter(Char::isDigit) }, label = { Text("IQ 1-100") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = speed, onValueChange = { speed = it.filter(Char::isDigit) }, label = { Text("Speed 1-100") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModelCapability.entries.forEach { cap ->
                            val on = cap in selectedCaps
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (on) SkyColors.Cyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable {
                                    selectedCaps = if (on) selectedCaps - cap else selectedCaps + cap
                                }
                            ) {
                                Text(cap.label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 10.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = modelId.isNotBlank(),
                    onClick = {
                        vm.addManualModel(
                            prov,
                            AiModelSpec(
                                id = modelId.trim(),
                                displayName = displayName.trim().ifBlank { modelId.trim() },
                                capabilities = selectedCaps.toList().ifEmpty { listOf(ModelCapability.CHAT) },
                                intelligenceScore = (intel.toIntOrNull() ?: 80).coerceIn(1, 100),
                                speedScore = (speed.toIntOrNull() ?: 80).coerceIn(1, 100),
                                costTier = 2
                            )
                        )
                        addingModelFor = null
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { addingModelFor = null }) { Text("Cancel") }
            }
        )
    }
}
