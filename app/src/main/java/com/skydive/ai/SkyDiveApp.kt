package com.skydive.ai

import android.app.Application
import com.skydive.ai.ai.AgentEngine
import com.skydive.ai.ai.AiClient
import com.skydive.ai.core.CryptoStore
import com.skydive.ai.core.WorkspaceRepository
import com.skydive.ai.skydive.SkyDiveController
import com.skydive.ai.skydive.VoiceController
import com.skydive.ai.tools.PhoneActions
import com.skydive.ai.tools.ToolExecutor

class AppContainer(app: Application) {
    val crypto = CryptoStore(app)
    val repo = WorkspaceRepository(app, crypto)
    val aiClient = AiClient()
    val phone = PhoneActions(app)
    val toolExecutor = ToolExecutor(repo, phone, aiClient.http)
    val agentEngine = AgentEngine(aiClient, toolExecutor)
    val voice = VoiceController(app)
    val skyDive = SkyDiveController(app, repo, aiClient, toolExecutor, phone, voice)
}

class SkyDiveApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.voice.release()
        super.onTerminate()
    }
}
