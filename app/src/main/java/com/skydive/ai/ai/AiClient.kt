package com.skydive.ai.ai

import com.skydive.ai.core.AiModelSpec
import com.skydive.ai.core.ApiProtocol
import com.skydive.ai.core.ApiProviderConfig
import com.skydive.ai.core.ModelCapability
import com.skydive.ai.core.ToolDefinition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class LlmToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String
)

sealed class ChatTurn {
    data class User(val text: String) : ChatTurn()
    data class Assistant(val text: String = "", val toolCalls: List<LlmToolCall> = emptyList()) : ChatTurn()
    data class ToolResult(val callId: String, val toolName: String, val content: String) : ChatTurn()
}

data class LlmResponse(
    val text: String,
    val toolCalls: List<LlmToolCall> = emptyList(),
    val rawFinishReason: String = "",
    val latencyMs: Long = 0
)

data class ProviderTestResult(
    val ok: Boolean,
    val latencyMs: Long,
    val message: String,
    val modelCount: Int? = null
)

class AiClient {

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun chat(
        provider: ApiProviderConfig,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
        tools: List<ToolDefinition> = emptyList(),
        temperature: Double = 0.4,
        maxTokens: Int = 2048
    ): Result<LlmResponse> = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        runCatching {
            val response = when (provider.protocol) {
                ApiProtocol.OPENAI_COMPAT -> callOpenAiCompatible(provider, apiKey, modelId, systemPrompt, turns, tools, temperature, maxTokens)
                ApiProtocol.ANTHROPIC -> callAnthropic(provider, apiKey, modelId, systemPrompt, turns, tools, temperature, maxTokens)
                ApiProtocol.GEMINI -> callGemini(provider, apiKey, modelId, systemPrompt, turns, tools, temperature, maxTokens)
            }
            response.copy(latencyMs = System.currentTimeMillis() - started)
        }
    }

    suspend fun testConnection(provider: ApiProviderConfig, apiKey: String): ProviderTestResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        runCatching {
            val discovered = fetchModels(provider, apiKey).getOrNull()
            val latency = System.currentTimeMillis() - started
            if (!discovered.isNullOrEmpty()) {
                return@withContext ProviderTestResult(
                    ok = true,
                    latencyMs = latency,
                    message = "Connected • ${discovered.size} models discovered",
                    modelCount = discovered.size
                )
            }
            // Fallback lightweight ping chat
            val modelId = provider.models.firstOrNull { it.enabled }?.id ?: provider.models.firstOrNull()?.id ?: "default"
            val ping = chat(
                provider = provider,
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = "Reply with only OK.",
                turns = listOf(ChatTurn.User("ping")),
                tools = emptyList(),
                temperature = 0.0,
                maxTokens = 16
            ).getOrThrow()
            ProviderTestResult(
                ok = true,
                latencyMs = ping.latencyMs,
                message = "Connected • replied \"${ping.text.trim().take(24)}\""
            )
        }.getOrElse { err ->
            ProviderTestResult(
                ok = false,
                latencyMs = System.currentTimeMillis() - started,
                message = err.message?.take(140) ?: "Connection failed"
            )
        }
    }

    suspend fun fetchModels(provider: ApiProviderConfig, apiKey: String): Result<List<AiModelSpec>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = provider.baseUrl.trimEnd('/')
            val reqBuilder = when (provider.protocol) {
                ApiProtocol.GEMINI -> {
                    val url = "$base/models?key=$apiKey"
                    Request.Builder().url(url).get()
                }
                ApiProtocol.ANTHROPIC -> {
                    Request.Builder().url("$base/models")
                        .header("x-api-key", apiKey)
                        .header("anthropic-version", "2023-06-01")
                        .get()
                }
                ApiProtocol.OPENAI_COMPAT -> {
                    Request.Builder().url("$base/models").apply {
                        if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey")
                    }.get()
                }
            }
            provider.extraHeaders.forEach { (k, v) -> if (k.isNotBlank()) reqBuilder.header(k, v) }

            http.newCall(reqBuilder.build()).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${extractErrorMessage(bodyStr)}")
                }
                val root = JSONObject(bodyStr)
                val out = mutableListOf<AiModelSpec>()
                when (provider.protocol) {
                    ApiProtocol.GEMINI -> {
                        val models = root.optJSONArray("models") ?: JSONArray()
                        for (i in 0 until models.length()) {
                            val m = models.getJSONObject(i)
                            val methods = m.optJSONArray("supportedGenerationMethods")
                            val supportsGen = methods == null || (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                            if (!supportsGen) continue
                            val rawName = m.optString("name").removePrefix("models/")
                            if (rawName.isBlank()) continue
                            val display = m.optString("displayName").ifBlank { rawName }
                            out.add(inferModelSpec(rawName, display))
                        }
                    }
                    else -> {
                        val data = root.optJSONArray("data") ?: JSONArray()
                        for (i in 0 until data.length()) {
                            val m = data.getJSONObject(i)
                            val id = m.optString("id").ifBlank { continue }
                            val display = m.optString("display_name", m.optString("name", id)).ifBlank { id }
                            out.add(inferModelSpec(id, display))
                        }
                    }
                }
                out.distinctBy { it.id }.take(60)
            }
        }
    }

    private fun inferModelSpec(id: String, displayName: String): AiModelSpec {
        val lower = id.lowercase()
        val caps = mutableSetOf(ModelCapability.CHAT, ModelCapability.TOOLS)
        var intel = 76
        var speed = 78
        var cost = 2

        if (lower.contains("mini") || lower.contains("flash") || lower.contains("haiku") || lower.contains("instant") || lower.contains("small") || lower.contains("8b")) {
            caps += ModelCapability.FAST
            caps += ModelCapability.BUDGET
            speed = 94
            cost = 1
        }
        if (lower.contains("pro") || lower.contains("opus") || lower.contains("sonnet") || lower.contains("gpt-4o") || lower.contains("large") || lower.contains("grok-3")) {
            intel = 92
            caps += ModelCapability.CODING
            caps += ModelCapability.AUTOMATION
        }
        if (lower.contains("o1") || lower.contains("o3") || lower.contains("r1") || lower.contains("reason") || lower.contains("thinking")) {
            caps += ModelCapability.REASONING
            intel = maxOf(intel, 93)
            speed = minOf(speed, 72)
        }
        if (lower.contains("coder") || lower.contains("codestral") || lower.contains("deepseek-chat")) {
            caps += ModelCapability.CODING
            intel = maxOf(intel, 86)
        }
        if (lower.contains("gemini") || lower.contains("4o") || lower.contains("claude") || lower.contains("vision") || lower.contains("vl")) {
            caps += ModelCapability.VISION
        }
        if (lower.contains("sonar") || lower.contains("search")) {
            caps += ModelCapability.RESEARCH
        }
        if (lower.contains("deepseek") || lower.contains("free") || lower.contains("llama")) {
            cost = 1
            caps += ModelCapability.BUDGET
        }
        return AiModelSpec(
            id = id,
            displayName = displayName.take(42),
            capabilities = caps.toList(),
            intelligenceScore = intel,
            speedScore = speed,
            costTier = cost,
            contextK = if (lower.contains("gemini")) 1000 else if (lower.contains("claude")) 200 else 128
        )
    }

    // --- OpenAI-compatible ---
    private fun callOpenAiCompatible(
        provider: ApiProviderConfig,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
        tools: List<ToolDefinition>,
        temperature: Double,
        maxTokens: Int
    ): LlmResponse {
        val url = "${provider.baseUrl.trimEnd('/')}/chat/completions"
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        turns.forEach { turn ->
            when (turn) {
                is ChatTurn.User -> messages.put(JSONObject().put("role", "user").put("content", turn.text))
                is ChatTurn.Assistant -> {
                    val obj = JSONObject().put("role", "assistant")
                    if (turn.text.isNotBlank()) obj.put("content", turn.text) else obj.put("content", JSONObject.NULL)
                    if (turn.toolCalls.isNotEmpty()) {
                        val calls = JSONArray()
                        turn.toolCalls.forEach { tc ->
                            calls.put(
                                JSONObject()
                                    .put("id", tc.id)
                                    .put("type", "function")
                                    .put("function", JSONObject().put("name", tc.name).put("arguments", tc.argumentsJson))
                            )
                        }
                        obj.put("tool_calls", calls)
                    }
                    messages.put(obj)
                }
                is ChatTurn.ToolResult -> {
                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", turn.callId)
                            .put("name", turn.toolName)
                            .put("content", turn.content)
                    )
                }
            }
        }

        val body = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("max_tokens", maxTokens)

        // Reasoning models like o1/o3 reject custom temperature
        val isReasoningLock = modelId.startsWith("o1") || modelId.startsWith("o3")
        if (!isReasoningLock) body.put("temperature", temperature)

        if (tools.isNotEmpty()) {
            val toolsArr = JSONArray()
            tools.forEach { t ->
                val schema = runCatching { JSONObject(t.parametersSchemaJson) }
                    .getOrDefault(JSONObject("""{"type":"object","properties":{}}"""))
                toolsArr.put(
                    JSONObject()
                        .put("type", "function")
                        .put(
                            "function",
                            JSONObject()
                                .put("name", t.name)
                                .put("description", t.description)
                                .put("parameters", schema)
                        )
                )
            }
            body.put("tools", toolsArr)
            body.put("tool_choice", "auto")
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
        if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $apiKey")
        if (provider.baseUrl.contains("openrouter.ai")) {
            reqBuilder.header("HTTP-Referer", "https://skydive-ai.app")
            reqBuilder.header("X-Title", "SkyDive AI")
        }
        provider.extraHeaders.forEach { (k, v) -> if (k.isNotBlank()) reqBuilder.header(k, v) }

        http.newCall(reqBuilder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("${provider.name} HTTP ${resp.code}: ${extractErrorMessage(respBody)}")
            }
            val root = JSONObject(respBody)
            val choice = root.getJSONArray("choices").getJSONObject(0)
            val msg = choice.getJSONObject("message")
            val text = msg.optString("content").takeIf { it != "null" }.orEmpty()
            val toolCalls = mutableListOf<LlmToolCall>()
            msg.optJSONArray("tool_calls")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val tc = arr.getJSONObject(i)
                    val fn = tc.getJSONObject("function")
                    toolCalls.add(
                        LlmToolCall(
                            id = tc.optString("id", "call_$i"),
                            name = fn.getString("name"),
                            argumentsJson = fn.optString("arguments", "{}")
                        )
                    )
                }
            }
            return LlmResponse(
                text = text,
                toolCalls = toolCalls,
                rawFinishReason = choice.optString("finish_reason")
            )
        }
    }

    // --- Anthropic Messages API ---
    private fun callAnthropic(
        provider: ApiProviderConfig,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
        tools: List<ToolDefinition>,
        temperature: Double,
        maxTokens: Int
    ): LlmResponse {
        val url = "${provider.baseUrl.trimEnd('/')}/messages"
        val messages = JSONArray()

        var i = 0
        while (i < turns.size) {
            when (val turn = turns[i]) {
                is ChatTurn.User -> {
                    messages.put(JSONObject().put("role", "user").put("content", turn.text))
                }
                is ChatTurn.Assistant -> {
                    val blocks = JSONArray()
                    if (turn.text.isNotBlank()) blocks.put(JSONObject().put("type", "text").put("text", turn.text))
                    turn.toolCalls.forEach { tc ->
                        val inputObj = runCatching { JSONObject(tc.argumentsJson) }.getOrDefault(JSONObject())
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_use")
                                .put("id", tc.id)
                                .put("name", tc.name)
                                .put("input", inputObj)
                        )
                    }
                    messages.put(JSONObject().put("role", "assistant").put("content", blocks))
                }
                is ChatTurn.ToolResult -> {
                    // Group consecutive tool results into a single user message for Anthropic
                    val blocks = JSONArray()
                    while (i < turns.size && turns[i] is ChatTurn.ToolResult) {
                        val tr = turns[i] as ChatTurn.ToolResult
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_result")
                                .put("tool_use_id", tr.callId)
                                .put("content", tr.content)
                        )
                        i++
                    }
                    messages.put(JSONObject().put("role", "user").put("content", blocks))
                    continue
                }
            }
            i++
        }

        val body = JSONObject()
            .put("model", modelId)
            .put("max_tokens", maxTokens)
            .put("temperature", temperature)
            .put("messages", messages)
        if (systemPrompt.isNotBlank()) body.put("system", systemPrompt)

        if (tools.isNotEmpty()) {
            val toolsArr = JSONArray()
            tools.forEach { t ->
                val schema = runCatching { JSONObject(t.parametersSchemaJson) }
                    .getOrDefault(JSONObject("""{"type":"object","properties":{}}"""))
                toolsArr.put(
                    JSONObject()
                        .put("name", t.name)
                        .put("description", t.description)
                        .put("input_schema", schema)
                )
            }
            body.put("tools", toolsArr)
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
        provider.extraHeaders.forEach { (k, v) -> if (k.isNotBlank()) reqBuilder.header(k, v) }

        http.newCall(reqBuilder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Anthropic HTTP ${resp.code}: ${extractErrorMessage(respBody)}")
            }
            val root = JSONObject(respBody)
            val contentArr = root.optJSONArray("content") ?: JSONArray()
            val textBuf = StringBuilder()
            val toolCalls = mutableListOf<LlmToolCall>()
            for (idx in 0 until contentArr.length()) {
                val block = contentArr.getJSONObject(idx)
                when (block.optString("type")) {
                    "text" -> {
                        if (textBuf.isNotEmpty()) textBuf.append("\n")
                        textBuf.append(block.optString("text"))
                    }
                    "tool_use" -> {
                        toolCalls.add(
                            LlmToolCall(
                                id = block.optString("id", "tu_$idx"),
                                name = block.getString("name"),
                                argumentsJson = block.optJSONObject("input")?.toString() ?: "{}"
                            )
                        )
                    }
                }
            }
            return LlmResponse(
                text = textBuf.toString(),
                toolCalls = toolCalls,
                rawFinishReason = root.optString("stop_reason")
            )
        }
    }

    // --- Google Gemini API ---
    private fun callGemini(
        provider: ApiProviderConfig,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        turns: List<ChatTurn>,
        tools: List<ToolDefinition>,
        temperature: Double,
        maxTokens: Int
    ): LlmResponse {
        val cleanModel = modelId.removePrefix("models/")
        val url = "${provider.baseUrl.trimEnd('/')}/models/$cleanModel:generateContent?key=$apiKey"

        val contents = JSONArray()
        turns.forEach { turn ->
            when (turn) {
                is ChatTurn.User -> {
                    contents.put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                    )
                }
                is ChatTurn.Assistant -> {
                    val parts = JSONArray()
                    if (turn.text.isNotBlank()) parts.put(JSONObject().put("text", turn.text))
                    turn.toolCalls.forEach { tc ->
                        val argsObj = runCatching { JSONObject(tc.argumentsJson) }.getOrDefault(JSONObject())
                        parts.put(
                            JSONObject().put(
                                "functionCall",
                                JSONObject().put("name", tc.name).put("args", argsObj)
                            )
                        )
                    }
                    contents.put(JSONObject().put("role", "model").put("parts", parts))
                }
                is ChatTurn.ToolResult -> {
                    contents.put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put(
                                        "functionResponse",
                                        JSONObject()
                                            .put("name", turn.toolName)
                                            .put("response", JSONObject().put("result", turn.content))
                                    )
                                )
                            )
                    )
                }
            }
        }

        val body = JSONObject()
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", temperature)
                    .put("maxOutputTokens", maxTokens)
            )
        if (systemPrompt.isNotBlank()) {
            body.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
        }
        if (tools.isNotEmpty()) {
            val decls = JSONArray()
            tools.forEach { t ->
                val rawSchema = runCatching { JSONObject(t.parametersSchemaJson) }
                    .getOrDefault(JSONObject("""{"type":"object","properties":{}}"""))
                decls.put(
                    JSONObject()
                        .put("name", t.name)
                        .put("description", t.description)
                        .put("parameters", sanitizeGeminiSchema(rawSchema))
                )
            }
            body.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", decls)))
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
        provider.extraHeaders.forEach { (k, v) -> if (k.isNotBlank()) reqBuilder.header(k, v) }

        http.newCall(reqBuilder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Gemini HTTP ${resp.code}: ${extractErrorMessage(respBody)}")
            }
            val root = JSONObject(respBody)
            val candidates = root.optJSONArray("candidates") ?: JSONArray()
            if (candidates.length() == 0) {
                return LlmResponse(text = "No response returned by Gemini.", rawFinishReason = "empty")
            }
            val candidate = candidates.getJSONObject(0)
            val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
            val textBuf = StringBuilder()
            val toolCalls = mutableListOf<LlmToolCall>()
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                if (p.has("text")) {
                    if (textBuf.isNotEmpty()) textBuf.append("\n")
                    textBuf.append(p.optString("text"))
                }
                p.optJSONObject("functionCall")?.let { fc ->
                    toolCalls.add(
                        LlmToolCall(
                            id = "gem_${i}_${System.nanoTime()}",
                            name = fc.getString("name"),
                            argumentsJson = fc.optJSONObject("args")?.toString() ?: "{}"
                        )
                    )
                }
            }
            return LlmResponse(
                text = textBuf.toString(),
                toolCalls = toolCalls,
                rawFinishReason = candidate.optString("finishReason")
            )
        }
    }

    private fun sanitizeGeminiSchema(schema: JSONObject): JSONObject {
        val clean = JSONObject()
        val keys = schema.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "additionalProperties" || k == "\$schema") continue
            val v = schema.get(k)
            clean.put(k, if (v is JSONObject) sanitizeGeminiSchema(v) else v)
        }
        return clean
    }

    private fun extractErrorMessage(body: String): String {
        return runCatching {
            val obj = JSONObject(body)
            when {
                obj.has("error") -> {
                    val e = obj.get("error")
                    if (e is JSONObject) e.optString("message", body) else e.toString()
                }
                obj.has("message") -> obj.optString("message")
                else -> body
            }
        }.getOrDefault(body).take(220)
    }
}
