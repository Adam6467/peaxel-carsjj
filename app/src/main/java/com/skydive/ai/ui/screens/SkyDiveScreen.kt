package com.skydive.ai.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.core.SkyDiveStatus
import com.skydive.ai.core.SkyDiveStep
import com.skydive.ai.skydive.SkyDiveAccessibilityService
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.components.GlassCard
import com.skydive.ai.ui.components.GradientActionButton
import com.skydive.ai.ui.components.ScreenListPadding
import com.skydive.ai.ui.components.SmallTag
import com.skydive.ai.ui.components.StatusPill
import com.skydive.ai.ui.theme.SkyColors
import kotlinx.coroutines.delay

@Composable
fun SkyDiveScreen(
    vm: SkyDiveViewModel,
    initialCommand: String = ""
) {
    val context = LocalContext.current
    val state by vm.skyDiveState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isListening by vm.voice.isListening.collectAsStateWithLifecycle()
    val partialVoice by vm.voice.partialText.collectAsStateWithLifecycle()

    var command by remember { mutableStateOf(initialCommand) }
    var dryRun by remember { mutableStateOf(settings.skyDiveDryRunDefault) }
    var accessibilityReady by remember { mutableStateOf(SkyDiveAccessibilityService.isConnected) }
    var overlayReady by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var micReady by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifReady by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(initialCommand) {
        if (initialCommand.isNotBlank()) command = initialCommand
    }

    // Refresh permission badges periodically as user returns from Android Settings
    LaunchedEffect(Unit) {
        while (true) {
            accessibilityReady = SkyDiveAccessibilityService.isConnected
            overlayReady = Settings.canDrawOverlays(context)
            micReady = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            notifReady = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            delay(1500)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micReady = granted
        if (granted) {
            vm.voice.startListening(
                onResult = { spoken -> command = spoken },
                onError = { vm.showToast(it) }
            )
        }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifReady = granted
    }

    val isActive = state.status == SkyDiveStatus.RUNNING || state.status == SkyDiveStatus.PAUSED || state.status == SkyDiveStatus.AWAITING_APPROVAL
    val pulse = rememberInfiniteTransition(label = "skydive_orb")
    val orbScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isActive) 1.09f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 800 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    val statusColor = when (state.status) {
        SkyDiveStatus.RUNNING -> SkyColors.Cyan
        SkyDiveStatus.PAUSED -> SkyColors.Amber
        SkyDiveStatus.AWAITING_APPROVAL -> SkyColors.Amber
        SkyDiveStatus.COMPLETED -> SkyColors.Emerald
        SkyDiveStatus.FAILED, SkyDiveStatus.STOPPED -> SkyColors.Coral
        SkyDiveStatus.IDLE -> SkyColors.Indigo
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenListPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SkyDive Mode", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                    Text("Autonomous full-phone AI autopilot", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(text = state.status.name.replace("_", " "), color = statusColor)
            }
        }

        // Hero Autopilot Orb Card
        item {
            GlassCard(
                borderColor = statusColor.copy(alpha = 0.5f),
                backgroundColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .scale(orbScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(statusColor.copy(alpha = 0.48f), statusColor.copy(alpha = 0.08f), Color.Transparent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(statusColor, SkyColors.Indigo)))
                                .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    if (!isActive && command.isNotBlank()) {
                                        vm.skyDive.startMission(command, dryRunOverride = dryRun)
                                    } else if (isActive) {
                                        vm.skyDive.togglePause()
                                    } else {
                                        if (micReady) {
                                            vm.voice.startListening(
                                                onResult = { spoken ->
                                                    command = spoken
                                                    vm.skyDive.startMission(spoken, dryRunOverride = dryRun)
                                                },
                                                onError = { vm.showToast(it) }
                                            )
                                        } else {
                                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    state.status == SkyDiveStatus.RUNNING -> Icons.Rounded.Pause
                                    state.status == SkyDiveStatus.PAUSED -> Icons.Rounded.PlayArrow
                                    isListening -> Icons.Rounded.MicOff
                                    else -> Icons.Rounded.RocketLaunch
                                },
                                contentDescription = "SkyDive",
                                tint = Color(0xFF04131E),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isListening && partialVoice.isNotBlank()) "\"$partialVoice\"" else state.currentBanner,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    state.activeDecision?.let { d ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pilot: ${d.modelName} (${d.providerName})",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyColors.Cyan
                        )
                    }

                    if (isActive && state.maxSteps > 0) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (state.stepIndex.toFloat() / state.maxSteps.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Step ${state.stepIndex} of ${state.maxSteps}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Safety Approval Gate Banner (appears when AI tries a sensitive action!)
        state.pendingApproval?.let { req ->
            item {
                GlassCard(
                    borderColor = SkyColors.Amber,
                    backgroundColor = SkyColors.Amber.copy(alpha = 0.12f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SkyColors.Amber)
                        Spacer(Modifier.width(8.dp))
                        Text("Safety Gate: Confirm Action", fontWeight = FontWeight.Bold, color = SkyColors.Amber)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(req.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Params: ${req.argsJson}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.skyDive.resolveApproval(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = SkyColors.Emerald, contentColor = Color(0xFF041C13)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Approve") }
                        OutlinedButton(
                            onClick = { vm.skyDive.resolveApproval(false) },
                            border = BorderStroke(1.dp, SkyColors.Coral),
                            modifier = Modifier.weight(1f)
                        ) { Text("Block", color = SkyColors.Coral) }
                    }
                }
            }
        }

        // Command Input Card
        item {
            GlassCard {
                Text("Tell SkyDive what to do on your phone", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("e.g. Open Settings and check battery, or open YouTube and search jazz") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        IconButton(onClick = {
                            if (isListening) {
                                vm.voice.stopListening()
                            } else if (micReady) {
                                vm.voice.startListening(
                                    onResult = { spoken -> command = spoken },
                                    onError = { vm.showToast(it) }
                                )
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }) {
                            Icon(
                                if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = "Speak command",
                                tint = if (isListening) SkyColors.Coral else SkyColors.Cyan
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SkyColors.Cyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = SkyColors.Emerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dry-Run Simulation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = dryRun, onCheckedChange = { dryRun = it })
                }

                Spacer(Modifier.height(8.dp))
                if (isActive) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { vm.skyDive.togglePause() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(if (state.status == SkyDiveStatus.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.status == SkyDiveStatus.PAUSED) "Resume" else "Pause")
                        }
                        Button(
                            onClick = { vm.skyDive.stopMission() },
                            colors = ButtonDefaults.buttonColors(containerColor = SkyColors.RoseDeep, contentColor = Color.White),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("KILL STOP", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    GradientActionButton(
                        text = if (dryRun) "Simulate SkyDive" else "Launch SkyDive",
                        icon = Icons.Rounded.RocketLaunch,
                        enabled = command.isNotBlank(),
                        onClick = { vm.skyDive.startMission(command, dryRunOverride = dryRun) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val chips = listOf(
                        "Open Settings and go to Battery",
                        "Set a timer for 5 minutes",
                        "Check my device battery and network",
                        "Search web for Jetpack Compose"
                    )
                    chips.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { command = preset }
                        ) {
                            Text(
                                preset,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Permissions Checklist
        item {
            GlassCard {
                Text("Device Permissions", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                PermissionRow(
                    title = "Accessibility Service",
                    subtitle = "Read screen & tap/type/scroll",
                    granted = accessibilityReady,
                    icon = Icons.Rounded.AccessibilityNew,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                Spacer(Modifier.height(6.dp))
                PermissionRow(
                    title = "Floating Pill Overlay",
                    subtitle = "Live mini status & Kill Switch over apps",
                    granted = overlayReady,
                    icon = Icons.Rounded.Layers,
                    onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                Spacer(Modifier.height(6.dp))
                PermissionRow(
                    title = "Microphone",
                    subtitle = "Hands-free voice commands",
                    granted = micReady,
                    icon = Icons.Rounded.Mic,
                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                Spacer(Modifier.height(6.dp))
                PermissionRow(
                    title = "Notifications",
                    subtitle = "Persistent status bar & Stop button",
                    granted = notifReady,
                    icon = Icons.Rounded.NotificationsActive,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }

        // Final Summary if completed
        if (state.finalSummary.isNotBlank()) {
            item {
                GlassCard(borderColor = statusColor.copy(alpha = 0.55f)) {
                    Text("Mission Report", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = statusColor)
                    Spacer(Modifier.height(4.dp))
                    Text(state.finalSummary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // Live Step Timeline
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Execution Feed (${state.steps.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
                if (!isActive && state.steps.isNotEmpty()) {
                    IconButton(onClick = { vm.skyDive.clearLog() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (state.steps.isEmpty()) {
            item {
                Text(
                    "Launch a SkyDive command above to watch every Sense → Think → Act step stream live here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.steps.reversed()) { step ->
                StepTimelineCard(step)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val color = if (granted) SkyColors.Emerald else SkyColors.Amber
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = "Enabled", tint = SkyColors.Emerald, modifier = Modifier.size(18.dp))
        } else {
            SmallTag("Enable", tint = SkyColors.Amber)
        }
    }
}

@Composable
private fun StepTimelineCard(step: SkyDiveStep) {
    val tint = when {
        !step.success -> SkyColors.Coral
        step.phase == "SENSE" -> SkyColors.Indigo
        step.phase == "ACT" -> SkyColors.Cyan
        step.phase == "DONE" -> SkyColors.Emerald
        step.phase == "GUARD" -> SkyColors.Amber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    GlassCard(contentPadding = 11.dp, borderColor = tint.copy(alpha = 0.35f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallTag("#${step.stepNumber} ${step.phase}", tint = tint)
            Spacer(Modifier.width(8.dp))
            Text(step.actionLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(4.dp))
        Text(step.thought, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        if (step.detail.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(step.detail, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}
