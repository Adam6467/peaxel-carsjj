package com.skydive.ai.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.skydive.ai.AppContainer
import com.skydive.ai.ai.MissionPlan
import com.skydive.ai.ai.MissionRouter
import com.skydive.ai.core.AiModelSpec
import com.skydive.ai.core.ApiProviderConfig
import com.skydive.ai.core.AppSettings
import com.skydive.ai.core.MemoryNote
import com.skydive.ai.core.MessageRole
import com.skydive.ai.core.MissionMessage
import com.skydive.ai.core.MissionThread
import com.skydive.ai.core.PresetData
import com.skydive.ai.core.ProviderPresetKind
import com.skydive.ai.core.RoutingStrategy
import com.skydive.ai.core.SkillDefinition
import com.skydive.ai.core.ToolDefinition
import com.skydive.ai.core.ToolExecutionTrace
import com.skydive.ai.skydive.SkyDiveState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SkyDiveViewModel(val container: AppContainer) : ViewModel() {

    private val repo = container.repo
    private val aiClient = container.aiClient
    private val agentEngine = container.agentEngine
    val skyDive = container.skyDive
    val voice = container.voice

    val providers: StateFlow<List<ApiProviderConfig>> = repo.providers
    val skills: StateFlow<List<SkillDefinition>> = repo.skills
    val tools: StateFlow<List<ToolDefinition>> = repo.tools
    val threads: StateFlow<List<MissionThread>> = repo.threads
    val activeThreadId: StateFlow<String?> = repo.activeThreadId
    val memories: StateFlow<List<MemoryNote>> = repo.memories
    val settings: StateFlow<AppSettings> = repo.settings
    val skyDiveState: StateFlow<SkyDiveState> = skyDive.state

    private val _isMissionBusy = MutableStateFlow(false)
    val isMissionBusy: StateFlow<Boolean> = _isMissionBusy.asStateFlow()

    private val _liveToolTraces = MutableStateFlow<List<ToolExecutionTrace>>(emptyList())
    val liveToolTraces: StateFlow<List<ToolExecutionTrace>> = _liveToolTraces.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _toolTestOutput = MutableStateFlow<String?>(null)
    val toolTestOutput: StateFlow<String?> = _toolTestOutput.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    // --- Mission Preview Router ---
    fun previewMissionPlan(draftPrompt: String): MissionPlan? {
        if (draftPrompt.isBlank()) return null
        return MissionRouter.plan(
            prompt = draftPrompt,
            readyProviders = repo.readyProviders(),
            allSkills = repo.skills.value,
            allTools = repo.tools.value,
            settings = repo.settings.value
        )
    }

    fun activeThread(): MissionThread? {
        val id = repo.activeThreadId.value
        return repo.threads.value.firstOrNull { it.id == id } ?: repo.threads.value.firstOrNull()
    }

    fun newThread() {
        repo.createThread("New Mission")
    }

    fun selectThread(id: String) = repo.selectThread(id)

    fun deleteThread(id: String) = repo.deleteThread(id)

    fun sendMission(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty() || _isMissionBusy.value) return
        val thread = activeThread() ?: repo.createThread("Main Mission")

        val plan = MissionRouter.plan(
            prompt = clean,
            readyProviders = repo.readyProviders(),
            allSkills = repo.skills.value,
            allTools = repo.tools.value,
            settings = repo.settings.value
        )

        repo.appendMessage(
            threadId = thread.id,
            message = MissionMessage(role = MessageRole.USER, content = clean),
            autoTitle = clean
        )

        if (plan == null) {
            repo.appendMessage(
                threadId = thread.id,
                message = MissionMessage(
                    role = MessageRole.ASSISTANT,
                    content = "No API key is active yet. Open **Vault**, tap any provider (Gemini, OpenAI, Claude, OpenRouter, Groq, DeepSeek, or Custom API), paste your key, and I'll auto-route every mission to the best AI.",
                    isError = true
                )
            )
            return
        }

        _isMissionBusy.value = true
        _liveToolTraces.value = emptyList()

        viewModelScope.launch {
            val apiKey = repo.getProviderApiKey(plan.provider.id)
            val result = agentEngine.runMissionTurn(
                plan = plan,
                apiKey = apiKey,
                history = thread.messages,
                userPrompt = clean,
                basePersona = repo.settings.value.systemPersona,
                onToolTrace = { trace ->
                    _liveToolTraces.value = _liveToolTraces.value + trace
                }
            )

            repo.appendMessage(
                threadId = thread.id,
                message = MissionMessage(
                    role = MessageRole.ASSISTANT,
                    content = result.text,
                    routerDecision = result.decision,
                    toolTraces = result.toolTraces,
                    isError = result.isError
                ),
                decision = result.decision
            )
            _isMissionBusy.value = false
            _liveToolTraces.value = emptyList()
        }
    }

    // --- Vault / Providers ---
    fun addPresetProvider(preset: ProviderPresetKind) {
        val cfg = PresetData.providerFromPreset(preset)
        repo.upsertProvider(cfg)
        showToast("Added ${preset.displayName}")
    }

    fun saveProvider(config: ApiProviderConfig, newApiKey: String?) {
        repo.upsertProvider(config, newApiKey)
        showToast("Saved ${config.name}")
    }

    fun deleteProvider(id: String) {
        repo.deleteProvider(id)
        showToast("Removed provider")
    }

    fun getMaskedKey(providerId: String): String = repo.getMaskedProviderKey(providerId)

    fun testProvider(provider: ApiProviderConfig) {
        if (_testingProviderId.value != null) return
        _testingProviderId.value = provider.id
        viewModelScope.launch {
            val key = repo.getProviderApiKey(provider.id)
            val res = aiClient.testConnection(provider, key)
            val updated = provider.copy(
                lastTestStatus = res.message,
                lastLatencyMs = res.latencyMs,
                lastTestedAt = System.currentTimeMillis()
            )
            repo.upsertProvider(updated)
            _testingProviderId.value = null
            showToast(if (res.ok) "${provider.name}: ${res.latencyMs}ms OK" else "${provider.name}: ${res.message}")
        }
    }

    fun fetchProviderModels(provider: ApiProviderConfig) {
        if (_testingProviderId.value != null) return
        _testingProviderId.value = provider.id
        viewModelScope.launch {
            val key = repo.getProviderApiKey(provider.id)
            val res = aiClient.fetchModels(provider, key)
            res.fold(
                onSuccess = { fetched ->
                    if (fetched.isNotEmpty()) {
                        val merged = (fetched + provider.models).distinctBy { it.id }
                        repo.upsertProvider(
                            provider.copy(
                                models = merged,
                                lastTestStatus = "Synced ${fetched.size} live models",
                                lastTestedAt = System.currentTimeMillis()
                            )
                        )
                        showToast("Synced ${fetched.size} models from ${provider.name}")
                    } else {
                        showToast("No models returned by ${provider.name}")
                    }
                },
                onFailure = { err ->
                    showToast("Model sync failed: ${err.message}")
                }
            )
            _testingProviderId.value = null
        }
    }

    fun addManualModel(provider: ApiProviderConfig, model: AiModelSpec) {
        val updated = provider.copy(models = (listOf(model) + provider.models).distinctBy { it.id })
        repo.upsertProvider(updated)
        showToast("Added model ${model.displayName}")
    }

    fun toggleModel(provider: ApiProviderConfig, modelId: String) {
        val updatedModels = provider.models.map {
            if (it.id == modelId) it.copy(enabled = !it.enabled) else it
        }
        repo.upsertProvider(provider.copy(models = updatedModels))
    }

    fun setRoutingStrategy(strategy: RoutingStrategy) {
        repo.updateSettings(repo.settings.value.copy(routingStrategy = strategy))
    }

    fun pinManualModel(providerId: String, modelId: String) {
        repo.updateSettings(
            repo.settings.value.copy(
                routingStrategy = RoutingStrategy.MANUAL,
                manualProviderId = providerId,
                manualModelId = modelId
            )
        )
        showToast("Locked manual AI model")
    }

    // --- Skills & Tools ---
    fun saveSkill(skill: SkillDefinition) {
        repo.upsertSkill(skill)
        showToast("Saved skill '${skill.name}'")
    }

    fun deleteSkill(id: String) = repo.deleteSkill(id)

    fun toggleSkill(id: String) = repo.toggleSkill(id)

    fun importSkillMarkdown(raw: String) {
        if (raw.isBlank()) return
        val s = repo.importSkillFromMarkdown(raw)
        showToast("Imported skill '${s.name}'")
    }

    fun saveTool(tool: ToolDefinition, newSecret: String? = null) {
        repo.upsertTool(tool, newSecret)
        showToast("Saved tool '${tool.name}'")
    }

    fun deleteTool(id: String) = repo.deleteTool(id)

    fun toggleTool(id: String) = repo.toggleTool(id)

    fun importToolsJson(raw: String) {
        repo.importToolDefinitionsJson(raw).fold(
            onSuccess = { count -> showToast("Imported $count custom tool(s)") },
            onFailure = { err -> showToast("Import failed: ${err.message}") }
        )
    }

    fun testTool(tool: ToolDefinition, argsJson: String) {
        _toolTestOutput.value = "Running ${tool.name}..."
        viewModelScope.launch {
            val trace = container.toolExecutor.execute(tool, argsJson)
            _toolTestOutput.value = "[${if (trace.success) "OK" else "ERR"} • ${trace.durationMs}ms]\n${trace.resultSummary}"
        }
    }

    fun clearToolTestOutput() {
        _toolTestOutput.value = null
    }

    // --- Memories & Settings ---
    fun deleteMemory(id: String) = repo.deleteMemory(id)

    fun saveMemory(title: String, content: String) {
        repo.saveMemory(title, content)
        showToast("Saved memory note")
    }

    fun updateSettings(newSettings: AppSettings) = repo.updateSettings(newSettings)

    fun exportWorkspaceJson(): String = repo.exportWorkspaceJson()

    fun importWorkspaceJson(raw: String) {
        repo.importWorkspaceJson(raw).fold(
            onSuccess = { showToast(it) },
            onFailure = { showToast("Import failed: ${it.message}") }
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SkyDiveViewModel(container) as T
                }
            }
    }
}
