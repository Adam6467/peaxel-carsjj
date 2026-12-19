package com.skydive.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skydive.ai.ui.SkyDiveViewModel
import com.skydive.ai.ui.navigation.SkyDiveRoot
import com.skydive.ai.ui.theme.SkyDiveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SkyDiveApp).container
        setContent {
            val vm: SkyDiveViewModel = viewModel(factory = SkyDiveViewModel.factory(container))
            val settings by vm.settings.collectAsStateWithLifecycle()
            SkyDiveTheme(darkTheme = settings.darkTheme) {
                SkyDiveRoot(vm = vm)
            }
        }
    }
}
