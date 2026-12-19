package com.skydive.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.core.MessageRole
import com.skydive.ai.core.MissionMessage
import com.skydive.ai.core.ToolExecutionTrace
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.components.GlassCard
import com.skydive.ai.ui.components.RichMarkdownText
import com.skydive.ai.ui.components.SmallTag
import com.skydive.ai.ui.components.StatusPill
import com.skydive.ai.ui.theme.SkyColors

@Composable
fun MissionScreen(
    vm: SkyDiveViewModel,
    onJumpToVault: () -> Unit,
    onJumpToSkyDive: (String) -> Unit
) {
    val context = LocalContext.current
    val providers by vm.providers.collectAsStateWithLifecycle()
    val skills by vm.skills.collectAsStateWithLifecycle()
    val tools by vm.tools.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val activeThreadId by vm.activeThreadId.collectAsStateWithLifecycle()
    val busy by vm.isMissionBusy.collectAsStateWithLifecycle()
    val liveTraces by vm.liveToolTraces.collectAsStateWithLifecycle()
    val isListening by vm.voice.isListening.collectAsStateWithLifecycle()
    val partialVoice by vm.voice.partialText.collectAsStateWithLifecycle()

    val readyCount = providers.count { it.enabled && (!it.requiresApiKey || it.hasApiKey) && it.models.any { m -> m.enabled } }
    val enabledSkills = skills.count { it.enabled }
    val enabledTools = tools.count { it.enabled }
    val activeThread = threads.firstOrNull { it.id == activeThreadId } ?: threads.firstOrNull()

    var draft by remember { mutableStateOf("") }
    var showThreadsDialog by remember { mutableStateOf(false) }

    val previewPlan = remember(draft, providers, skills, tools) {
        if (draft.trim().length >= 3) vm.previewMissionPlan(draft) else null
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.voice.startListening(
                onResult = { spoken -> draft = if (draft.isBlank()) spoken else "$draft $spoken" },
                onError = { vm.showToast(it) }
            )
        } else {
            vm.showToast("Microphone permission denied")
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeThread?.messages?.size, busy, liveTraces.size) {
        val count = (activeThread?.messages?.size ?: 0) + if (busy) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp)
    ) {
        // Top Command Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(SkyColors.Cyan, SkyColors.Indigo))
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Mission Control",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = activeThread?.title ?: "Main Mission",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showThreadsDialog = true }) {
                    Icon(Icons.Rounded.Forum, contentDescription = "Missions", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable { vm.newThread() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Mission", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Status Telemetry Ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                text = if (readyCount > 0) "$readyCount APIs Live" else "Add API Key",
                color = if (readyCount > 0) SkyColors.Emerald else SkyColors.Amber,
                modifier = Modifier.clickable { onJumpToVault() }
            )
            StatusPill(text = "$enabledSkills Skills", color = SkyColors.Indigo)
            StatusPill(text = "$enabledTools Tools", color = SkyColors.Cyan)
        }

        // Quick-start setup banner if no API configured
        if (readyCount == 0) {
            GlassCard(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                borderColor = SkyColors.Amber.copy(alpha = 0.55f),
                backgroundColor = SkyColors.Amber.copy(alpha = 0.08f),
                onClick = onJumpToVault
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SkyColors.Amber)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Connect your AI APIs", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Text("Tap to add Gemini, OpenAI, Claude, OpenRouter, Groq, DeepSeek, or custom endpoints.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Message Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val msgs = activeThread?.messages.orEmpty()
            items(msgs, key = { it.id }) { msg ->
                MissionMessageCard(msg = msg)
            }

            if (busy) {
                item(key = "busy_indicator") {
                    GlassCard(borderColor = SkyColors.Cyan.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SkyColors.Cyan
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Routing & executing mission...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (liveTraces.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            liveTraces.forEach { t ->
                                ToolTraceChip(t)
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }

            if (msgs.size <= 1) {
                item(key = "quick_prompts") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Quick Missions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    val suggestions = listOf(
                        "Compare Gemini Flash vs GPT-4o mini for phone automation",
                        "Write a clean Kotlin coroutine retry helper",
                        "Save a note called Goals with my 3 priorities today",
                        "Open Chrome and search best Android tips"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.forEach { s ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (s.startsWith("Open ")) onJumpToSkyDive(s) else draft = s
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (s.startsWith("Open ")) Icons.Rounded.RocketLaunch else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (s.startsWith("Open ")) SkyColors.Indigo else SkyColors.Cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(s, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Auto-Router Preview Pill
        AnimatedVisibility(visible = previewPlan != null) {
            previewPlan?.let { plan ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SkyColors.Cyan.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, SkyColors.Cyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SkyColors.Cyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Auto-Pick: ${plan.model.displayName} (${plan.provider.name}) • ${plan.decision.category.label}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SkyColors.Cyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (plan.decision.category.name == "SKYDIVE") {
                            Spacer(Modifier.width(6.dp))
                            SmallTag(text = "SkyDive ↗", tint = SkyColors.Indigo)
                        }
                    }
                }
            }
        }

        // Composer Bar (sits above floating bottom nav bar)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 92.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = {
                        if (isListening) {
                            vm.voice.stopListening()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                vm.voice.startListening(
                                    onResult = { spoken -> draft = if (draft.isBlank()) spoken else "$draft $spoken" },
                                    onError = { vm.showToast(it) }
                                )
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Voice",
                        tint = if (isListening) SkyColors.Coral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = if (isListening && partialVoice.isNotBlank()) partialVoice else draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            if (isListening) "Listening..." else "Describe your mission...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )

                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (draft.isNotBlank() && !busy) {
                                Brush.linearGradient(listOf(SkyColors.Cyan, SkyColors.Indigo))
                            } else {
                                Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                            }
                        )
                        .clickable(enabled = draft.isNotBlank() && !busy) {
                            val toSend = draft
                            draft = ""
                            vm.sendMission(toSend)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (busy) Icons.Rounded.Stop else Icons.Rounded.Send,
                        contentDescription = "Launch Mission",
                        tint = if (draft.isNotBlank() && !busy) Color(0xFF04131E) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showThreadsDialog) {
        AlertDialog(
            onDismissRequest = { showThreadsDialog = false },
            title = { Text("Mission History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    threads.forEach { th ->
                        val isActive = th.id == activeThread?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    vm.selectThread(th.id)
                                    showThreadsDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(th.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${th.messages.size} messages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { vm.deleteThread(th.id) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = SkyColors.Coral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.newThread()
                    showThreadsDialog = false
                }) { Text("New Mission") }
            },
            dismissButton = {
                TextButton(onClick = { showThreadsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MissionMessageCard(msg: MissionMessage) {
    val isUser = msg.role == MessageRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(msg.content, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (msg.isError) SkyColors.Coral.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            ) {
                msg.routerDecision?.let { d ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SmallTag("${d.modelName}", tint = SkyColors.Cyan)
                        SmallTag(d.providerName, tint = SkyColors.Indigo)
                        SmallTag("${d.confidence}% match", tint = SkyColors.Emerald)
                        d.activeSkillNames.forEach { sk ->
                            SmallTag(sk, tint = SkyColors.Amber)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if (msg.toolTraces.isNotEmpty()) {
                    msg.toolTraces.forEach { trace ->
                        ToolTraceChip(trace)
                        Spacer(Modifier.height(4.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                }

                RichMarkdownText(
                    text = msg.content,
                    color = if (msg.isError) SkyColors.Coral else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ToolTraceChip(trace: ToolExecutionTrace) {
    var expanded by remember { mutableStateOf(false) }
    val tint = if (trace.success) SkyColors.Emerald else SkyColors.Coral
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.09f))
            .border(1.dp, tint.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .clickable { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (trace.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Build, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                "${trace.toolName} (${trace.durationMs}ms)",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                Text("Args: ${trace.argsJson}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text("Result: ${trace.resultSummary}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
