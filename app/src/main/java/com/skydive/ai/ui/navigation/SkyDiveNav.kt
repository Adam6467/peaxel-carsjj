package com.skydive.ai.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.screens.ArsenalScreen
import com.skydive.ai.ui.screens.MissionScreen
import com.skydive.ai.ui.screens.SettingsScreen
import com.skydive.ai.ui.screens.SkyDiveScreen
import com.skydive.ai.ui.screens.VaultScreen
import com.skydive.ai.ui.theme.SkyColors

enum class SkyTab(val label: String, val icon: ImageVector) {
    MISSION("Mission", Icons.Rounded.AutoAwesome),
    SKYDIVE("SkyDive", Icons.Rounded.RocketLaunch),
    VAULT("Vault", Icons.Rounded.Key),
    ARSENAL("Arsenal", Icons.Rounded.Extension),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun SkyDiveRoot(vm: SkyDiveViewModel) {
    var currentTab by remember { mutableStateOf(SkyTab.MISSION) }
    var skyDiveSeed by remember { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val toast by vm.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toast) {
        toast?.let { msg ->
            snackbar.showSnackbar(msg)
            vm.consumeToast()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier.padding(bottom = 86.dp)
            )
        }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
        ) {
            when (currentTab) {
                SkyTab.MISSION -> MissionScreen(
                    vm = vm,
                    onJumpToVault = { currentTab = SkyTab.VAULT },
                    onJumpToSkyDive = { cmd ->
                        skyDiveSeed = cmd
                        currentTab = SkyTab.SKYDIVE
                    }
                )
                SkyTab.SKYDIVE -> SkyDiveScreen(vm = vm, initialCommand = skyDiveSeed)
                SkyTab.VAULT -> VaultScreen(vm = vm)
                SkyTab.ARSENAL -> ArsenalScreen(vm = vm)
                SkyTab.SETTINGS -> SettingsScreen(vm = vm)
            }

            // Floating Glassmorphic Bottom Navigation Dock
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkyTab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        val accent = if (tab == SkyTab.SKYDIVE) SkyColors.Indigo else SkyColors.Cyan
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { currentTab = tab }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = tab.label,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
