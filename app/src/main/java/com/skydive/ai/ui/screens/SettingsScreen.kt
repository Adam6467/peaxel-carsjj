package com.skydive.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.components.GlassCard
import com.skydive.ai.ui.components.ScreenListPadding
import com.skydive.ai.ui.components.SectionHeader
import com.skydive.ai.ui.theme.SkyColors

@Composable
fun SettingsScreen(vm: SkyDiveViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    var showImportDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenListPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings",
                subtitle = "SkyDive safety guardrails, memory & backup"
            )
        }

        // Appearance
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Obsidian Dark Mode", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("High-contrast command deck palette", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.darkTheme,
                        onCheckedChange = { vm.updateSettings(settings.copy(darkTheme = it)) }
                    )
                }
            }
        }

        // SkyDive Safety Guardrails
        item {
            GlassCard(borderColor = SkyColors.Emerald.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = SkyColors.Emerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("SkyDive Safety & Autopilot", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(10.dp))

                ToggleSetting(
                    title = "Confirm sensitive actions",
                    subtitle = "Pause before tapping pay, buy, delete, or send",
                    checked = settings.skyDiveConfirmSensitive,
                    onChange = { vm.updateSettings(settings.copy(skyDiveConfirmSensitive = it)) }
                )
                ToggleSetting(
                    title = "Floating pill overlay",
                    subtitle = "Show draggable Stop button over other apps",
                    checked = settings.skyDiveShowOverlay,
                    onChange = { vm.updateSettings(settings.copy(skyDiveShowOverlay = it)) }
                )
                ToggleSetting(
                    title = "Speak status aloud (TTS)",
                    subtitle = "Read mission completions & safety prompts",
                    checked = settings.skyDiveSpeakResponses,
                    onChange = { vm.updateSettings(settings.copy(skyDiveSpeakResponses = it)) }
                )
                ToggleSetting(
                    title = "Default to Dry-Run simulation",
                    subtitle = "Preview actions before actually tapping",
                    checked = settings.skyDiveDryRunDefault,
                    onChange = { vm.updateSettings(settings.copy(skyDiveDryRunDefault = it)) }
                )

                Spacer(Modifier.height(8.dp))
                Text("Max steps per SkyDive mission: ${settings.skyDiveMaxSteps}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Slider(
                    value = settings.skyDiveMaxSteps.toFloat(),
                    onValueChange = { vm.updateSettings(settings.copy(skyDiveMaxSteps = it.toInt())) },
                    valueRange = 5f..40f,
                    steps = 6
                )
            }
        }

        // Persona
        item {
            var persona by remember(settings.systemPersona) { mutableStateOf(settings.systemPersona) }
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = SkyColors.Indigo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Core AI Persona", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = persona,
                    onValueChange = { persona = it },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        vm.updateSettings(settings.copy(systemPersona = persona.trim()))
                        vm.showToast("Persona saved")
                    }
                ) { Text("Save Persona") }
            }
        }

        // Backup & Transfer
        item {
            GlassCard {
                Text("Workspace Backup", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("Exports providers, skills, tools & memories (raw API keys are never exported for your security).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val json = vm.exportWorkspaceJson()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("SkyDive Workspace", json))
                            vm.showToast("Copied backup JSON to clipboard")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import JSON", fontSize = 12.sp)
                    }
                }
            }
        }

        // On-Device Memory Notes
        item {
            Text("Saved AI Memory (${memories.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
        }
        if (memories.isEmpty()) {
            item {
                Text("Ask Mission Control to \"save a note\" and it will appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(memories, key = { it.id }) { m ->
                GlassCard(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text(m.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.deleteMemory(m.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = SkyColors.Coral, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Workspace Backup") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste exported JSON") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = raw.isNotBlank(),
                    onClick = {
                        vm.importWorkspaceJson(raw)
                        showImportDialog = false
                    }
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
