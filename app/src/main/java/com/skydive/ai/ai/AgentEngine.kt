package com.skydive.ai.ai

import com.skydive.ai.core.MessageRole
import com.skydive.ai.core.MissionMessage
import com.skydive.ai.core.RouterDecision
import com.skydive.ai.core.SkillDefinition
import com.skydive.ai.core.ToolDefinition
import com.skydive.ai.core.ToolExecutionTrace
import com.skydive.ai.tools.ToolExecutor

data class AgentRunResult(
    val text: String,
    val decision: RouterDecision,
    val toolTraces: List<ToolExecutionTrace>,
    val isError: Boolean = false
)

class AgentEngine(
    private val aiClient: AiClient,
    private val toolExecutor: ToolExecutor
) {

    suspend fun runMissionTurn(
        plan: MissionPlan,
        apiKey: String,
        history: List<MissionMessage>,
        userPrompt: String,
        basePersona: String,
        maxToolRounds: Int = 5,
        onToolTrace: (ToolExecutionTrace) -> Unit = {}
    ): AgentRunResult {
        val systemPrompt = buildSystemPrompt(basePersona, plan.matchedSkills, plan.activeTools)
        val turns = mutableListOf<ChatTurn>()

        // Include recent conversation context
        history.takeLast(12).forEach { msg ->
            when (msg.role) {
                MessageRole.USER -> turns.add(ChatTurn.User(msg.content))
                MessageRole.ASSISTANT -> if (!msg.isError && msg.content.isNotBlank()) {
                    turns.add(ChatTurn.Assistant(text = msg.content))
                }
                MessageRole.SYSTEM -> Unit
            }
        }
        turns.add(ChatTurn.User(userPrompt))

        val traces = mutableListOf<ToolExecutionTrace>()
        val toolMap = plan.activeTools.associateBy { it.name }

        repeat(maxToolRounds) {
            val result = aiClient.chat(
                provider = plan.provider,
                apiKey = apiKey,
                modelId = plan.model.id,
                systemPrompt = systemPrompt,
                turns = turns,
                tools = plan.activeTools,
                temperature = 0.4,
                maxTokens = 2048
            )

            val response = result.getOrElse { err ->
                return AgentRunResult(
                    text = "Mission failed on **${plan.model.displayName}** (${plan.provider.name}):\n${err.message}",
                    decision = plan.decision,
                    toolTraces = traces,
                    isError = true
                )
            }

            if (response.toolCalls.isEmpty()) {
                val finalText = response.text.ifBlank { "Done. (No text returned by model.)" }
                return AgentRunResult(
                    text = finalText,
                    decision = plan.decision,
                    toolTraces = traces
                )
            }

            // Record assistant tool request turn
            turns.add(ChatTurn.Assistant(text = response.text, toolCalls = response.toolCalls))

            // Execute each tool call
            for (tc in response.toolCalls) {
                val toolDef = toolMap[tc.name]
                val trace = if (toolDef != null) {
                    toolExecutor.execute(toolDef, tc.argumentsJson)
                } else {
                    ToolExecutionTrace(
                        toolName = tc.name,
                        argsJson = tc.argumentsJson,
                        resultSummary = "ERROR: Tool '${tc.name}' is not available or disabled.",
                        success = false
                    )
                }
                traces.add(trace)
                onToolTrace(trace)
                turns.add(ChatTurn.ToolResult(tc.id, tc.name, trace.resultSummary))
            }
        }

        return AgentRunResult(
            text = "Reached max tool rounds ($maxToolRounds). Check the tool trace above for completed actions.",
            decision = plan.decision,
            toolTraces = traces
        )
    }

    private fun buildSystemPrompt(
        basePersona: String,
        skills: List<SkillDefinition>,
        tools: List<ToolDefinition>
    ): String = buildString {
        appendLine(basePersona)
        if (skills.isNotEmpty()) {
            appendLine("\n## Active Skills")
            skills.forEach { s ->
                appendLine("### ${s.name}")
                appendLine(s.instructions)
            }
        }
        if (tools.isNotEmpty()) {
            appendLine("\n## Tools Policy")
            appendLine("You have ${tools.size} tools available. Use them when they genuinely help fulfill the user's mission. Do not fabricate tool outputs.")
        }
    }
}
