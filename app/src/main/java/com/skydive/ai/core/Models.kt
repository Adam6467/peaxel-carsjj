package com.skydive.ai.core

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

@Serializable
enum class ApiProtocol(val label: String) {
    OPENAI_COMPAT("OpenAI Compatible"),
    ANTHROPIC("Anthropic Messages"),
    GEMINI("Google Gemini")
}

@Serializable
enum class ProviderPresetKind(val displayName: String, val protocol: ApiProtocol, val defaultBaseUrl: String, val docsHint: String) {
    OPENAI("OpenAI", ApiProtocol.OPENAI_COMPAT, "https://api.openai.com/v1", "sk-..."),
    ANTHROPIC("Anthropic Claude", ApiProtocol.ANTHROPIC, "https://api.anthropic.com/v1", "sk-ant-..."),
    GEMINI("Google Gemini", ApiProtocol.GEMINI, "https://generativelanguage.googleapis.com/v1beta", "AIza..."),
    OPENROUTER("OpenRouter", ApiProtocol.OPENAI_COMPAT, "https://openrouter.ai/api/v1", "sk-or-v1-..."),
    GROQ("Groq", ApiProtocol.OPENAI_COMPAT, "https://api.groq.com/openai/v1", "gsk_..."),
    DEEPSEEK("DeepSeek", ApiProtocol.OPENAI_COMPAT, "https://api.deepseek.com/v1", "sk-..."),
    MISTRAL("Mistral", ApiProtocol.OPENAI_COMPAT, "https://api.mistral.ai/v1", "..."),
    XAI("xAI (Grok)", ApiProtocol.OPENAI_COMPAT, "https://api.x.ai/v1", "xai-..."),
    TOGETHER("Together AI", ApiProtocol.OPENAI_COMPAT, "https://api.together.xyz/v1", "..."),
    PERPLEXITY("Perplexity", ApiProtocol.OPENAI_COMPAT, "https://api.perplexity.ai", "pplx-..."),
    OLLAMA("Ollama / Local", ApiProtocol.OPENAI_COMPAT, "http://10.0.2.2:11434/v1", "Optional (ollama)"),
    CUSTOM("Custom API", ApiProtocol.OPENAI_COMPAT, "https://your-endpoint.com/v1", "Bearer key")
}

@Serializable
enum class ModelCapability(val label: String) {
    CHAT("Chat"),
    REASONING("Reasoning"),
    CODING("Coding"),
    VISION("Vision"),
    TOOLS("Tools"),
    FAST("Fast"),
    AUTOMATION("Phone Agent"),
    RESEARCH("Research"),
    BUDGET("Low Cost")
}

@Serializable
enum class RoutingStrategy(val label: String, val description: String) {
    AUTO_BEST("Auto Best Match", "Scores every enabled model by mission type, tools & speed"),
    FASTEST("Fastest", "Prioritizes ultra-low latency models for snappy replies"),
    CHEAPEST("Lowest Cost", "Favors budget and free-tier models whenever capable"),
    SMARTEST("Max Intelligence", "Always picks the strongest reasoning/coding model"),
    MANUAL("Manual Lock", "Always uses your pinned default model")
}

@Serializable
enum class MissionCategory(val label: String) {
    SKYDIVE("SkyDive Phone Control"),
    CODING("Coding & Engineering"),
    RESEARCH("Research & Analysis"),
    REASONING("Deep Reasoning"),
    TOOLS("API & Tool Automation"),
    CREATIVE("Writing & Creative"),
    FAST_CHAT("Quick Q&A")
}

@Serializable
data class AiModelSpec(
    val id: String,
    val displayName: String,
    val capabilities: List<ModelCapability> = listOf(ModelCapability.CHAT, ModelCapability.TOOLS),
    val intelligenceScore: Int = 75, // 1..100
    val speedScore: Int = 75,        // 1..100
    val costTier: Int = 2,           // 1=free/cheap, 2=balanced, 3=premium
    val contextK: Int = 128,
    val enabled: Boolean = true
)

@Serializable
data class ApiProviderConfig(
    val id: String = newId(),
    val name: String,
    val preset: ProviderPresetKind = ProviderPresetKind.CUSTOM,
    val protocol: ApiProtocol = preset.protocol,
    val baseUrl: String = preset.defaultBaseUrl,
    val hasApiKey: Boolean = false,
    val requiresApiKey: Boolean = true,
    val enabled: Boolean = true,
    val extraHeaders: Map<String, String> = emptyMap(),
    val models: List<AiModelSpec> = emptyList(),
    val lastTestStatus: String? = null,
    val lastLatencyMs: Long? = null,
    val lastTestedAt: Long? = null
)

@Serializable
data class SkillDefinition(
    val id: String = newId(),
    val name: String,
    val category: String = "General",
    val description: String,
    val instructions: String,
    val triggerKeywords: List<String> = emptyList(),
    val preferredCategory: MissionCategory? = null,
    val boundToolIds: List<String> = emptyList(),
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)

@Serializable
enum class ToolKind(val label: String) {
    BUILTIN("Built-in"),
    HTTP_API("Custom REST API")
}

@Serializable
data class ToolDefinition(
    val id: String = newId(),
    val name: String,
    val description: String,
    val kind: ToolKind = ToolKind.BUILTIN,
    val enabled: Boolean = true,
    val isPhoneAction: Boolean = false,
    val requiresConfirmation: Boolean = false,
    // JSON Schema object string for function calling arguments
    val parametersSchemaJson: String = """{"type":"object","properties":{}}""",
    // For HTTP_API tools:
    val endpointUrl: String = "",
    val httpMethod: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val bodyTemplate: String = "",
    val secretHeaderName: String = "",
    val secretVaultKey: String = ""
)

@Serializable
data class RouterDecision(
    val providerId: String,
    val providerName: String,
    val modelId: String,
    val modelName: String,
    val category: MissionCategory,
    val confidence: Int,
    val rationale: String,
    val activeSkillNames: List<String> = emptyList(),
    val activeToolCount: Int = 0
)

@Serializable
data class ToolExecutionTrace(
    val id: String = newId(),
    val toolName: String,
    val argsJson: String,
    val resultSummary: String,
    val success: Boolean,
    val durationMs: Long = 0
)

@Serializable
enum class MessageRole { USER, ASSISTANT, SYSTEM }

@Serializable
data class MissionMessage(
    val id: String = newId(),
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val routerDecision: RouterDecision? = null,
    val toolTraces: List<ToolExecutionTrace> = emptyList(),
    val isError: Boolean = false
)

@Serializable
data class MissionThread(
    val id: String = newId(),
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val messages: List<MissionMessage> = emptyList(),
    val lastDecision: RouterDecision? = null
)

@Serializable
data class MemoryNote(
    val id: String = newId(),
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class SkyDiveStatus { IDLE, RUNNING, PAUSED, AWAITING_APPROVAL, COMPLETED, FAILED, STOPPED }

@Serializable
data class SkyDiveStep(
    val stepNumber: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val phase: String, // SENSE, THINK, ACT, VERIFY, GUARD, DONE, ERROR
    val thought: String,
    val actionLabel: String,
    val detail: String = "",
    val success: Boolean = true
)

@Serializable
data class PendingApproval(
    val id: String = newId(),
    val actionName: String,
    val summary: String,
    val reason: String,
    val argsJson: String
)

@Serializable
data class AppSettings(
    val routingStrategy: RoutingStrategy = RoutingStrategy.AUTO_BEST,
    val manualProviderId: String? = null,
    val manualModelId: String? = null,
    val darkTheme: Boolean = true,
    val skyDiveMaxSteps: Int = 20,
    val skyDiveStepDelayMs: Long = 900L,
    val skyDiveSpeakResponses: Boolean = true,
    val skyDiveShowOverlay: Boolean = true,
    val skyDiveConfirmSensitive: Boolean = true,
    val skyDiveDryRunDefault: Boolean = false,
    val sensitiveKeywords: List<String> = listOf(
        "pay", "purchase", "buy", "checkout", "transfer", "wire",
        "send money", "delete", "uninstall", "factory reset", "confirm order",
        "submit payment", "send message", "place order"
    ),
    val systemPersona: String = "You are SkyDive AI, an elite autonomous Android mission controller and personal assistant. Be decisive, concise, structured, and transparent about actions taken."
)

@Serializable
data class WorkspaceExport(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val providers: List<ApiProviderConfig> = emptyList(),
    val skills: List<SkillDefinition> = emptyList(),
    val tools: List<ToolDefinition> = emptyList(),
    val memories: List<MemoryNote> = emptyList(),
    val settings: AppSettings = AppSettings()
)
