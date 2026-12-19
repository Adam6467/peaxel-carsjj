package com.skydive.ai.tools

import com.skydive.ai.core.ToolDefinition
import com.skydive.ai.core.ToolExecutionTrace
import com.skydive.ai.core.ToolKind
import com.skydive.ai.core.WorkspaceRepository
import com.skydive.ai.skydive.SkyDiveAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class ToolExecutor(
    private val repo: WorkspaceRepository,
    private val phone: PhoneActions,
    private val http: OkHttpClient
) {

    suspend fun execute(
        tool: ToolDefinition,
        argsJson: String,
        dryRun: Boolean = false
    ): ToolExecutionTrace = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val args = runCatching { JSONObject(argsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        val outcome = runCatching {
            if (dryRun && tool.isPhoneAction && tool.name != "phone_screen_read" && tool.name != "device_status") {
                return@runCatching "[DRY-RUN] Would execute ${tool.name} with $args"
            }
            when (tool.kind) {
                ToolKind.BUILTIN -> executeBuiltIn(tool.name, args)
                ToolKind.HTTP_API -> executeCustomHttp(tool, args)
            }
        }
        val elapsed = System.currentTimeMillis() - started
        outcome.fold(
            onSuccess = { res ->
                val isErr = res.startsWith("ERROR:")
                ToolExecutionTrace(
                    toolName = tool.name,
                    argsJson = argsJson,
                    resultSummary = res.take(4000),
                    success = !isErr,
                    durationMs = elapsed
                )
            },
            onFailure = { err ->
                ToolExecutionTrace(
                    toolName = tool.name,
                    argsJson = argsJson,
                    resultSummary = "ERROR: ${err.message ?: "Execution failed"}",
                    success = false,
                    durationMs = elapsed
                )
            }
        )
    }

    private fun executeBuiltIn(name: String, args: JSONObject): String {
        val accessibility = SkyDiveAccessibilityService.instance
        return when (name) {
            "phone_open_app" -> phone.openApp(args.optString("app"))
            "phone_intent" -> phone.performIntent(
                action = args.optString("action"),
                target = args.optString("target"),
                text = args.optString("text")
            )
            "phone_screen_read" -> {
                if (accessibility == null) {
                    "ERROR: SkyDive Accessibility Service is not enabled yet. Enable it in SkyDive > Permissions."
                } else {
                    accessibility.captureScreenTree()
                }
            }
            "phone_tap" -> {
                if (accessibility == null) {
                    "ERROR: SkyDive Accessibility Service is not enabled."
                } else {
                    val text = args.optString("text")
                    if (text.isNotBlank()) {
                        if (accessibility.clickNodeByText(text)) "Tapped element matching '$text'"
                        else "ERROR: No visible element matching '$text' found on screen."
                    } else if (args.has("x") && args.has("y")) {
                        val x = args.optDouble("x", -1.0).toFloat()
                        val y = args.optDouble("y", -1.0).toFloat()
                        if (accessibility.tapAt(x, y)) "Tapped coordinates ($x, $y)"
                        else "ERROR: Gesture tap failed at ($x, $y)."
                    } else {
                        "ERROR: Provide either 'text' or both 'x' and 'y'."
                    }
                }
            }
            "phone_type" -> {
                if (accessibility == null) {
                    "ERROR: SkyDive Accessibility Service is not enabled."
                } else {
                    val text = args.optString("text")
                    val hint = args.optString("target_hint").ifBlank { null }
                    val submit = args.optBoolean("submit", false)
                    if (accessibility.typeText(text, hint, submit)) {
                        "Typed '$text'${if (submit) " and submitted" else ""}"
                    } else {
                        "ERROR: Could not find an editable input field on screen."
                    }
                }
            }
            "phone_scroll" -> {
                if (accessibility == null) {
                    "ERROR: SkyDive Accessibility Service is not enabled."
                } else {
                    val dir = args.optString("direction", "down")
                    if (accessibility.scroll(dir)) "Scrolled $dir"
                    else "ERROR: Scroll gesture failed for '$dir'."
                }
            }
            "phone_nav" -> {
                if (accessibility == null) {
                    "ERROR: SkyDive Accessibility Service is not enabled."
                } else {
                    val act = args.optString("action", "back")
                    if (accessibility.performNav(act)) "Performed navigation: $act"
                    else "ERROR: Navigation action '$act' failed."
                }
            }
            "device_status" -> phone.getDeviceStatus(args.optBoolean("include_apps", false))
            "http_request" -> {
                val url = args.optString("url").trim()
                if (url.isBlank()) return "ERROR: Missing 'url'."
                val method = args.optString("method", "GET").uppercase()
                val bodyStr = args.optString("body")
                val headersObj = args.optJSONObject("headers")
                val headersMap = mutableMapOf<String, String>()
                headersObj?.keys()?.forEach { k -> headersMap[k] = headersObj.optString(k) }
                performHttp(url, method, headersMap, bodyStr)
            }
            "memory_save" -> {
                val title = args.optString("title").ifBlank { "Note" }
                val content = args.optString("content")
                val saved = repo.saveMemory(title, content)
                "Saved memory '${saved.title}'"
            }
            "memory_search" -> {
                val q = args.optString("query")
                val matches = repo.searchMemories(q)
                val arr = JSONArray()
                matches.forEach { m ->
                    arr.put(JSONObject().put("title", m.title).put("content", m.content))
                }
                if (matches.isEmpty()) "No memories matched '$q'." else arr.toString()
            }
            "calculator" -> {
                val expr = args.optString("expression")
                val value = SafeMath.evaluate(expr)
                if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e15) {
                    "$expr = ${value.toLong()}"
                } else {
                    "$expr = $value"
                }
            }
            "clipboard_get" -> phone.getClipboardText().ifBlank { "(Clipboard is empty)" }
            "clipboard_set" -> phone.setClipboardText(args.optString("text"))
            else -> "ERROR: Unknown built-in tool '$name'."
        }
    }

    private fun executeCustomHttp(tool: ToolDefinition, args: JSONObject): String {
        if (tool.endpointUrl.isBlank()) {
            return "ERROR: Custom tool '${tool.name}' has no Endpoint URL configured yet."
        }
        val secret = repo.getToolSecret(tool)
        val method = tool.httpMethod.uppercase()

        // Substitute {{param}} placeholders inside URL
        var resolvedUrl = tool.endpointUrl
        val keys = args.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val encoded = URLEncoder.encode(args.optString(k), "UTF-8")
            resolvedUrl = resolvedUrl.replace("{{$k}}", encoded)
        }
        resolvedUrl = resolvedUrl.replace("{{API_KEY}}", URLEncoder.encode(secret, "UTF-8"))

        // Headers with secret substitution
        val headers = mutableMapOf<String, String>()
        tool.headers.forEach { (k, v) ->
            headers[k] = v.replace("{{API_KEY}}", secret)
        }
        if (tool.secretHeaderName.isNotBlank() && secret.isNotBlank()) {
            val value = if (tool.secretHeaderName.equals("Authorization", ignoreCase = true) && !secret.startsWith("Bearer ", true)) {
                "Bearer $secret"
            } else secret
            headers[tool.secretHeaderName] = value
        }

        val body = when {
            method == "GET" || method == "HEAD" -> ""
            tool.bodyTemplate.isNotBlank() -> {
                var tpl = tool.bodyTemplate
                val argKeys = args.keys()
                while (argKeys.hasNext()) {
                    val k = argKeys.next()
                    tpl = tpl.replace("{{$k}}", args.optString(k))
                }
                tpl.replace("{{API_KEY}}", secret)
            }
            else -> args.toString()
        }
        return performHttp(resolvedUrl, method, headers, body)
    }

    private fun performHttp(
        url: String,
        method: String,
        headers: Map<String, String>,
        bodyStr: String
    ): String {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> if (k.isNotBlank()) builder.header(k, v) }
        val jsonMedia = "application/json; charset=utf-8".toMediaType()
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> if (bodyStr.isBlank()) builder.delete() else builder.delete(bodyStr.toRequestBody(jsonMedia))
            "POST", "PUT", "PATCH" -> builder.method(method, bodyStr.ifBlank { "{}" }.toRequestBody(jsonMedia))
            else -> builder.get()
        }
        http.newCall(builder.build()).execute().use { resp ->
            val respText = resp.body?.string().orEmpty().take(3500)
            return if (resp.isSuccessful) {
                "HTTP ${resp.code}: $respText"
            } else {
                "ERROR: HTTP ${resp.code}: $respText"
            }
        }
    }
}
