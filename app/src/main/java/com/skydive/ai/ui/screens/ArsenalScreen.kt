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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.core.SkillDefinition
import com.skydive.ai.core.ToolDefinition
import com.skydive.ai.core.ToolKind
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.components.GlassCard
import com.skydive.ai.ui.components.GradientActionButton
import com.skydive.ai.ui.components.ScreenListPadding
import com.skydive.ai.ui.components.SectionHeader
import com.skydive.ai.ui.components.SmallTag
import com.skydive.ai.ui.theme.SkyColors

@Composable
fun ArsenalScreen(vm: SkyDiveViewModel) {
    val skills by vm.skills.collectAsStateWithLifecycle()
    val tools by vm.tools.collectAsStateWithLifecycle()
    val testOutput by vm.toolTestOutput.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) } // 0 = Skills, 1 = Tools
    var editingSkill by remember { mutableStateOf<SkillDefinition?>(null) }
    var showSkillImport by remember { mutableStateOf(false) }
    var editingTool by remember { mutableStateOf<ToolDefinition?>(null) }
    var showToolImport by remember { mutableStateOf(false) }
    var testingTool by remember { mutableStateOf<ToolDefinition?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenListPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Arsenal",
                subtitle = "${skills.count { it.enabled }} skills & ${tools.count { it.enabled }} tools armed",
                trailing = {
                    GradientActionButton(
                        text = if (tab == 0) "New Skill" else "New Tool",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            if (tab == 0) {
                                editingSkill = SkillDefinition(
                                    name = "",
                                    category = "Custom",
                                    description = "",
                                    instructions = ""
                                )
                            } else {
                                editingTool = ToolDefinition(
                                    name = "",
                                    description = "",
                                    kind = ToolKind.HTTP_API,
                                    httpMethod = "POST",
                                    parametersSchemaJson = """{"type":"object","properties":{"query":{"type":"string"}},"required":["query"]}"""
                                )
                            }
                        }
                    )
                }
            )
        }

        // Segmented Tabs + Import button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (tab == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (tab == 0) SkyColors.Cyan else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { tab = 0 }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = if (tab == 0) SkyColors.Cyan else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Skills (${skills.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (tab == 0) SkyColors.Cyan else MaterialTheme.colorScheme.onSurface)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (tab == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (tab == 1) SkyColors.Indigo else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { tab = 1 }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = if (tab == 1) SkyColors.Indigo else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tools (${tools.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (tab == 1) SkyColors.Indigo else MaterialTheme.colorScheme.onSurface)
                    }
                }
                IconButton(
                    onClick = { if (tab == 0) showSkillImport = true else showToolImport = true }
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "Import", tint = SkyColors.Cyan)
                }
            }
        }

        if (tab == 0) {
            items(skills, key = { it.id }) { sk ->
                GlassCard(borderColor = if (sk.enabled) SkyColors.Cyan.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(sk.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                SmallTag(sk.category, tint = SkyColors.Indigo)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(sk.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(checked = sk.enabled, onCheckedChange = { vm.toggleSkill(sk.id) })
                    }
                    if (sk.triggerKeywords.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            sk.triggerKeywords.take(8).forEach { kw ->
                                SmallTag(kw, tint = SkyColors.Cyan)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { editingSkill = sk }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit", fontSize = 12.sp)
                        }
                        if (!sk.isBuiltIn) {
                            IconButton(onClick = { vm.deleteSkill(sk.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = SkyColors.Coral)
                            }
                        }
                    }
                }
            }
        } else {
            items(tools, key = { it.id }) { tool ->
                GlassCard(borderColor = if (tool.enabled) SkyColors.Emerald.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tool.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                SmallTag(
                                    text = if (tool.kind == ToolKind.BUILTIN) (if (tool.isPhoneAction) "Phone" else "Built-in") else tool.httpMethod,
                                    tint = if (tool.isPhoneAction) SkyColors.Indigo else if (tool.kind == ToolKind.HTTP_API) SkyColors.Amber else SkyColors.Cyan
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (tool.kind == ToolKind.HTTP_API && tool.endpointUrl.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(tool.endpointUrl, fontSize = 10.sp, color = SkyColors.Cyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Switch(checked = tool.enabled, onCheckedChange = { vm.toggleTool(tool.id) })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                vm.clearToolTestOutput()
                                testingTool = tool
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test", fontSize = 12.sp)
                        }
                        if (tool.kind == ToolKind.HTTP_API) {
                            OutlinedButton(onClick = { editingTool = tool }, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", fontSize = 12.sp)
                            }
                            IconButton(onClick = { vm.deleteTool(tool.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = SkyColors.Coral)
                            }
                        }
                    }
                }
            }
        }
    }

    // Skill Editor Dialog
    editingSkill?.let { sk ->
        var name by remember(sk.id) { mutableStateOf(sk.name) }
        var category by remember(sk.id) { mutableStateOf(sk.category) }
        var desc by remember(sk.id) { mutableStateOf(sk.description) }
        var triggers by remember(sk.id) { mutableStateOf(sk.triggerKeywords.joinToString(", ")) }
        var instructions by remember(sk.id) { mutableStateOf(sk.instructions) }

        AlertDialog(
            onDismissRequest = { editingSkill = null },
            title = { Text(if (sk.name.isBlank()) "Create Skill" else "Edit Skill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Skill Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = triggers, onValueChange = { triggers = it }, label = { Text("Trigger keywords (comma separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Skill Instructions (Markdown)") }, minLines = 4, maxLines = 6, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && instructions.isNotBlank(),
                    onClick = {
                        vm.saveSkill(
                            sk.copy(
                                name = name.trim(),
                                category = category.trim().ifBlank { "Custom" },
                                description = desc.trim().ifBlank { "Custom skill" },
                                triggerKeywords = triggers.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                instructions = instructions.trim()
                            )
                        )
                        editingSkill = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSkill = null }) { Text("Cancel") } }
        )
    }

    // SKILL.md Importer
    if (showSkillImport) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSkillImport = false },
            title = { Text("Import SKILL.md") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste SKILL.md with optional YAML frontmatter") },
                    placeholder = { Text("---\nname: Social Pro\ntriggers: tweet, post\n---\nWrite punchy threads...") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = raw.isNotBlank(),
                    onClick = {
                        vm.importSkillMarkdown(raw)
                        showSkillImport = false
                    }
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showSkillImport = false }) { Text("Cancel") } }
        )
    }

    // Custom REST Tool Editor
    editingTool?.let { t ->
        var name by remember(t.id) { mutableStateOf(t.name) }
        var desc by remember(t.id) { mutableStateOf(t.description) }
        var url by remember(t.id) { mutableStateOf(t.endpointUrl) }
        var method by remember(t.id) { mutableStateOf(t.httpMethod) }
        var schema by remember(t.id) { mutableStateOf(t.parametersSchemaJson) }
        var secretHeader by remember(t.id) { mutableStateOf(t.secretHeaderName.ifBlank { "Authorization" }) }
        var secretVal by remember(t.id) { mutableStateOf("") }
        var confirmReq by remember(t.id) { mutableStateOf(t.requiresConfirmation) }

        AlertDialog(
            onDismissRequest = { editingTool = null },
            title = { Text(if (t.name.isBlank()) "Create Custom API Tool" else "Edit ${t.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.replace(" ", "_") }, label = { Text("Tool Name (snake_case)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("What this tool does") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Endpoint URL (supports {{param}})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                            val sel = method == m
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { method = m }
                            ) {
                                Text(m, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 11.sp)
                            }
                        }
                    }
                    OutlinedTextField(value = secretHeader, onValueChange = { secretHeader = it }, label = { Text("Auth Header Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = secretVal, onValueChange = { secretVal = it }, label = { Text("Secret / Token (encrypted)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = schema, onValueChange = { schema = it }, label = { Text("Parameters JSON Schema") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Require SkyDive approval", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = confirmReq, onCheckedChange = { confirmReq = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.saveTool(
                            t.copy(
                                name = name.trim(),
                                description = desc.trim().ifBlank { "Custom API tool" },
                                endpointUrl = url.trim(),
                                httpMethod = method,
                                parametersSchemaJson = schema.trim(),
                                secretHeaderName = secretHeader.trim(),
                                requiresConfirmation = confirmReq
                            ),
                            newSecret = if (secretVal.isNotBlank()) secretVal else null
                        )
                        editingTool = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingTool = null }) { Text("Cancel") } }
        )
    }

    // Bulk Tool JSON Importer (OpenAI / MCP style)
    if (showToolImport) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showToolImport = false },
            title = { Text("Import Tools JSON") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste OpenAI/MCP tool JSON object or array") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = raw.isNotBlank(),
                    onClick = {
                        vm.importToolsJson(raw)
                        showToolImport = false
                    }
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showToolImport = false }) { Text("Cancel") } }
        )
    }

    // Live Tool Tester
    testingTool?.let { t ->
        var argsJson by remember(t.id) { mutableStateOf("{}") }
        AlertDialog(
            onDismissRequest = { testingTool = null },
            title = { Text("Test ${t.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Schema: ${t.parametersSchemaJson}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                    OutlinedTextField(value = argsJson, onValueChange = { argsJson = it }, label = { Text("Arguments JSON") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    if (!testOutput.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(testOutput.orEmpty(), modifier = Modifier.padding(10.dp), fontSize = 11.sp, maxLines = 10, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.testTool(t, argsJson) }) { Text("Run Test") }
            },
            dismissButton = {
                TextButton(onClick = { testingTool = null }) { Text("Close") }
            }
        )
    }
}
