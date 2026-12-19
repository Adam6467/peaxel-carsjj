package com.skydive.ai.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class PersistedWorkspace(
    val providers: List<ApiProviderConfig> = emptyList(),
    val skills: List<SkillDefinition> = emptyList(),
    val tools: List<ToolDefinition> = emptyList(),
    val threads: List<MissionThread> = emptyList(),
    val activeThreadId: String? = null,
    val memories: List<MemoryNote> = emptyList(),
    val settings: AppSettings = AppSettings()
)

class WorkspaceRepository(context: Context, val crypto: CryptoStore) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val stateFile = File(context.filesDir, "workspace_state.json")

    private val _providers = MutableStateFlow<List<ApiProviderConfig>>(emptyList())
    val providers: StateFlow<List<ApiProviderConfig>> = _providers.asStateFlow()

    private val _skills = MutableStateFlow<List<SkillDefinition>>(emptyList())
    val skills: StateFlow<List<SkillDefinition>> = _skills.asStateFlow()

    private val _tools = MutableStateFlow<List<ToolDefinition>>(emptyList())
    val tools: StateFlow<List<ToolDefinition>> = _tools.asStateFlow()

    private val _threads = MutableStateFlow<List<MissionThread>>(emptyList())
    val threads: StateFlow<List<MissionThread>> = _threads.asStateFlow()

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryNote>>(emptyList())
    val memories: StateFlow<List<MemoryNote>> = _memories.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        loadOrSeed()
    }

    private fun loadOrSeed() {
        val loaded = if (stateFile.exists()) {
            runCatching {
                json.decodeFromString<PersistedWorkspace>(stateFile.readText())
            }.getOrNull()
        } else null

        if (loaded == null || loaded.providers.isEmpty()) {
            _providers.value = PresetData.initialProviders()
            _skills.value = PresetData.initialSkills()
            _tools.value = PresetData.initialTools()
            val firstThread = MissionThread(
                title = "Main Mission",
                messages = listOf(
                    MissionMessage(
                        role = MessageRole.ASSISTANT,
                        content = "Welcome to **SkyDive AI**. Add one or more API keys in **Vault**, attach **Skills & Tools** in **Arsenal**, and I will automatically select the best AI model for every mission — or launch **SkyDive** to control your phone hands-free."
                    )
                )
            )
            _threads.value = listOf(firstThread)
            _activeThreadId.value = firstThread.id
            _memories.value = emptyList()
            _settings.value = AppSettings()
            persist()
        } else {
            // Sync hasApiKey flags against Keystore truth
            _providers.value = loaded.providers.map { p ->
                p.copy(hasApiKey = crypto.hasSecret(crypto.providerKeyId(p.id)))
            }
            _skills.value = loaded.skills.ifEmpty { PresetData.initialSkills() }
            _tools.value = mergeMissingBuiltInTools(loaded.tools)
            _threads.value = loaded.threads.ifEmpty { listOf(MissionThread(title = "Main Mission")) }
            _activeThreadId.value = loaded.activeThreadId ?: _threads.value.first().id
            _memories.value = loaded.memories
            _settings.value = loaded.settings
        }
    }

    private fun mergeMissingBuiltInTools(existing: List<ToolDefinition>): List<ToolDefinition> {
        val existingIds = existing.map { it.id }.toSet()
        val missing = PresetData.initialTools().filter { it.id !in existingIds }
        return existing + missing
    }

    @Synchronized
    private fun persist() {
        runCatching {
            val payload = PersistedWorkspace(
                providers = _providers.value,
                skills = _skills.value,
                tools = _tools.value,
                threads = _threads.value.take(50),
                activeThreadId = _activeThreadId.value,
                memories = _memories.value.take(200),
                settings = _settings.value
            )
            val tmp = File(stateFile.parentFile, "workspace_state.json.tmp")
            tmp.writeText(json.encodeToString(payload))
            tmp.renameTo(stateFile)
        }
    }

    // --- Providers & API Keys ---
    fun upsertProvider(config: ApiProviderConfig, newApiKey: String? = null) {
        if (newApiKey != null) {
            crypto.putSecret(crypto.providerKeyId(config.id), newApiKey)
        }
        val keyPresent = crypto.hasSecret(crypto.providerKeyId(config.id))
        val updated = config.copy(hasApiKey = keyPresent)
        val list = _providers.value.toMutableList()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx >= 0) list[idx] = updated else list.add(0, updated)
        _providers.value = list
        persist()
    }

    fun deleteProvider(providerId: String) {
        crypto.deleteSecret(crypto.providerKeyId(providerId))
        _providers.value = _providers.value.filterNot { it.id == providerId }
        if (_settings.value.manualProviderId == providerId) {
            updateSettings(_settings.value.copy(manualProviderId = null, manualModelId = null))
        }
        persist()
    }

    fun getProviderApiKey(providerId: String): String =
        crypto.getSecret(crypto.providerKeyId(providerId)).orEmpty()

    fun getMaskedProviderKey(providerId: String): String =
        crypto.maskSecret(crypto.providerKeyId(providerId))

    fun readyProviders(): List<ApiProviderConfig> = _providers.value.filter {
        it.enabled && (!it.requiresApiKey || it.hasApiKey) && it.models.any { m -> m.enabled }
    }

    // --- Skills ---
    fun upsertSkill(skill: SkillDefinition) {
        val list = _skills.value.toMutableList()
        val idx = list.indexOfFirst { it.id == skill.id }
        if (idx >= 0) list[idx] = skill else list.add(0, skill)
        _skills.value = list
        persist()
    }

    fun deleteSkill(skillId: String) {
        _skills.value = _skills.value.filterNot { it.id == skillId }
        persist()
    }

    fun toggleSkill(skillId: String) {
        _skills.value = _skills.value.map { if (it.id == skillId) it.copy(enabled = !it.enabled) else it }
        persist()
    }

    // --- Tools ---
    fun upsertTool(tool: ToolDefinition, newSecret: String? = null) {
        val vaultKey = if (tool.kind == ToolKind.HTTP_API && tool.secretHeaderName.isNotBlank()) {
            crypto.toolSecretId(tool.id)
        } else tool.secretVaultKey
        if (newSecret != null && vaultKey.isNotBlank()) {
            crypto.putSecret(vaultKey, newSecret)
        }
        val finalTool = tool.copy(secretVaultKey = vaultKey)
        val list = _tools.value.toMutableList()
        val idx = list.indexOfFirst { it.id == finalTool.id }
        if (idx >= 0) list[idx] = finalTool else list.add(0, finalTool)
        _tools.value = list
        persist()
    }

    fun deleteTool(toolId: String) {
        val t = _tools.value.firstOrNull { it.id == toolId } ?: return
        if (t.kind == ToolKind.BUILTIN) return
        if (t.secretVaultKey.isNotBlank()) crypto.deleteSecret(t.secretVaultKey)
        _tools.value = _tools.value.filterNot { it.id == toolId }
        persist()
    }

    fun toggleTool(toolId: String) {
        _tools.value = _tools.value.map { if (it.id == toolId) it.copy(enabled = !it.enabled) else it }
        persist()
    }

    fun getToolSecret(tool: ToolDefinition): String =
        if (tool.secretVaultKey.isBlank()) "" else crypto.getSecret(tool.secretVaultKey).orEmpty()

    // --- Missions / Threads ---
    fun createThread(title: String = "New Mission"): MissionThread {
        val thread = MissionThread(title = title)
        _threads.value = listOf(thread) + _threads.value
        _activeThreadId.value = thread.id
        persist()
        return thread
    }

    fun selectThread(threadId: String) {
        if (_threads.value.any { it.id == threadId }) {
            _activeThreadId.value = threadId
            persist()
        }
    }

    fun deleteThread(threadId: String) {
        val remaining = _threads.value.filterNot { it.id == threadId }
        if (remaining.isEmpty()) {
            val fresh = MissionThread(title = "Main Mission")
            _threads.value = listOf(fresh)
            _activeThreadId.value = fresh.id
        } else {
            _threads.value = remaining
            if (_activeThreadId.value == threadId) _activeThreadId.value = remaining.first().id
        }
        persist()
    }

    fun appendMessage(threadId: String, message: MissionMessage, decision: RouterDecision? = null, autoTitle: String? = null) {
        _threads.value = _threads.value.map { thread ->
            if (thread.id == threadId) {
                val newTitle = if (autoTitle != null && (thread.title == "New Mission" || thread.title == "Main Mission")) {
                    autoTitle.take(36).trim().ifBlank { thread.title }
                } else thread.title
                thread.copy(
                    title = newTitle,
                    updatedAt = System.currentTimeMillis(),
                    messages = thread.messages + message,
                    lastDecision = decision ?: thread.lastDecision
                )
            } else thread
        }
        persist()
    }

    // --- Memory ---
    fun saveMemory(title: String, content: String): MemoryNote {
        val existing = _memories.value.firstOrNull { it.title.equals(title.trim(), ignoreCase = true) }
        val note = if (existing != null) {
            existing.copy(content = content.trim(), updatedAt = System.currentTimeMillis())
        } else {
            MemoryNote(title = title.trim(), content = content.trim())
        }
        _memories.value = listOf(note) + _memories.value.filterNot { it.id == note.id }
        persist()
        return note
    }

    fun searchMemories(query: String): List<MemoryNote> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return _memories.value.take(10)
        return _memories.value.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q)
        }
    }

    fun deleteMemory(id: String) {
        _memories.value = _memories.value.filterNot { it.id == id }
        persist()
    }

    // --- Settings ---
    fun updateSettings(newSettings: AppSettings) {
        _settings.value = newSettings
        persist()
    }

    // --- Export / Import (excludes raw API keys for safety!) ---
    fun exportWorkspaceJson(): String {
        val export = WorkspaceExport(
            providers = _providers.value.map { it.copy(hasApiKey = false) },
            skills = _skills.value,
            tools = _tools.value,
            memories = _memories.value,
            settings = _settings.value
        )
        return json.encodeToString(export)
    }

    fun importWorkspaceJson(rawJson: String): Result<String> = runCatching {
        val parsed = json.decodeFromString<WorkspaceExport>(rawJson)
        var addedSkills = 0
        var addedTools = 0
        var addedProviders = 0

        parsed.providers.forEach { incoming ->
            if (_providers.value.none { it.id == incoming.id || (it.name == incoming.name && it.baseUrl == incoming.baseUrl) }) {
                upsertProvider(incoming.copy(hasApiKey = false))
                addedProviders++
            }
        }
        parsed.skills.forEach { incoming ->
            if (_skills.value.none { it.id == incoming.id || it.name.equals(incoming.name, ignoreCase = true) }) {
                upsertSkill(incoming)
                addedSkills++
            }
        }
        parsed.tools.forEach { incoming ->
            if (_tools.value.none { it.id == incoming.id || it.name.equals(incoming.name, ignoreCase = true) }) {
                upsertTool(incoming)
                addedTools++
            }
        }
        parsed.memories.forEach { incoming ->
            saveMemory(incoming.title, incoming.content)
        }
        updateSettings(parsed.settings.copy(manualProviderId = _settings.value.manualProviderId))
        "Imported $addedProviders providers, $addedSkills skills, $addedTools tools"
    }

    fun importToolDefinitionsJson(rawJson: String): Result<Int> = runCatching {
        val root = org.json.JSONTokener(rawJson.trim()).nextValue()
        val arr = when (root) {
            is org.json.JSONArray -> root
            is org.json.JSONObject -> {
                when {
                    root.has("tools") -> root.getJSONArray("tools")
                    else -> org.json.JSONArray().put(root)
                }
            }
            else -> error("Expected JSON object or array")
        }
        var count = 0
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val fn = if (obj.has("function") && obj.optJSONObject("function") != null) obj.getJSONObject("function") else obj
            val name = fn.optString("name").trim().ifBlank { continue }
            val desc = fn.optString("description").trim().ifBlank { "Imported custom tool" }
            val paramsObj = fn.optJSONObject("parameters") ?: fn.optJSONObject("inputSchema") ?: org.json.JSONObject("""{"type":"object","properties":{}}""")
            val url = obj.optString("endpointUrl", fn.optString("url", ""))
            val method = obj.optString("httpMethod", "POST").uppercase()
            val headersMap = mutableMapOf<String, String>()
            obj.optJSONObject("headers")?.let { h ->
                h.keys().forEach { k -> headersMap[k] = h.optString(k) }
            }
            val tool = ToolDefinition(
                name = name.replace(Regex("[^a-zA-Z0-9_-]"), "_"),
                description = desc,
                kind = ToolKind.HTTP_API,
                enabled = true,
                parametersSchemaJson = paramsObj.toString(),
                endpointUrl = url,
                httpMethod = method,
                headers = headersMap,
                bodyTemplate = obj.optString("bodyTemplate", ""),
                secretHeaderName = obj.optString("secretHeaderName", "")
            )
            upsertTool(tool)
            count++
        }
        count
    }

    fun importSkillFromMarkdown(rawText: String, fallbackName: String = "Imported Skill"): SkillDefinition {
        val text = rawText.trim()
        var name = fallbackName
        var description = "Custom imported skill instructions"
        var category = "Custom"
        var body = text
        var triggers = emptyList<String>()

        if (text.startsWith("---")) {
            val end = text.indexOf("---", startIndex = 3)
            if (end > 3) {
                val frontmatter = text.substring(3, end).lines()
                frontmatter.forEach { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).trim().lowercase()
                        val value = line.substring(idx + 1).trim().trim('"', '\'')
                        when (key) {
                            "name" -> if (value.isNotBlank()) name = value
                            "description" -> if (value.isNotBlank()) description = value
                            "category" -> if (value.isNotBlank()) category = value
                            "triggers", "keywords" -> triggers = value.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        }
                    }
                }
                body = text.substring(end + 3).trim()
            }
        }
        val skill = SkillDefinition(
            name = name,
            category = category,
            description = description,
            instructions = body.ifBlank { text },
            triggerKeywords = triggers,
            enabled = true,
            isBuiltIn = false
        )
        upsertSkill(skill)
        return skill
    }
}
