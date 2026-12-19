package com.skydive.ai.ai

import com.skydive.ai.core.AiModelSpec
import com.skydive.ai.core.ApiProviderConfig
import com.skydive.ai.core.AppSettings
import com.skydive.ai.core.MissionCategory
import com.skydive.ai.core.ModelCapability
import com.skydive.ai.core.RouterDecision
import com.skydive.ai.core.RoutingStrategy
import com.skydive.ai.core.SkillDefinition
import com.skydive.ai.core.ToolDefinition

data class MissionPlan(
    val decision: RouterDecision,
    val provider: ApiProviderConfig,
    val model: AiModelSpec,
    val matchedSkills: List<SkillDefinition>,
    val activeTools: List<ToolDefinition>
)

object MissionRouter {

    private val skyDiveWords = listOf(
        "open ", "launch ", "tap ", "click ", "scroll", "swipe", "turn on", "turn off",
        "settings", "wifi", "wi-fi", "bluetooth", "alarm", "timer", "dial ", "call ",
        "sms", "whatsapp", "instagram", "youtube", "chrome", "spotify", "on my phone",
        "on phone", "in phone", "skydive", "battery", "go back", "go home", "screen"
    )
    private val codingWords = listOf(
        "code", "kotlin", "java", "python", "javascript", "typescript", "react", "compose",
        "android studio", "gradle", "bug", "crash", "stacktrace", "error", "sql", "regex",
        "function", "class ", "api endpoint", "json", "html", "css", "script", "refactor", "git"
    )
    private val researchWords = listOf(
        "research", "compare", "analyze", "analysis", "report", "pros and cons", "versus",
        " vs ", "best ", "top ", "deep dive", "explain in detail", "sources", "market", "benchmark"
    )
    private val reasoningWords = listOf(
        "prove", "math", "equation", "logic", "puzzle", "strategy", "architecture",
        "step by step", "calculate", "optimize", "tradeoff", "trade-off", "debug why"
    )
    private val toolWords = listOf(
        "fetch ", "webhook", "remember", "save note", "memory", "clipboard", "http", "url",
        "request", "automate", "schedule", "remind", "todo", "grocery", "list"
    )
    private val creativeWords = listOf(
        "write a", "draft", "story", "poem", "caption", "post", "email", "letter",
        "bio", "slogan", "rewrite", "tone", "translate", "summarize"
    )

    fun classify(prompt: String, forceSkyDive: Boolean = false): MissionCategory {
        if (forceSkyDive) return MissionCategory.SKYDIVE
        val lower = " ${prompt.lowercase()} "
        fun hits(words: List<String>) = words.count { lower.contains(it) }

        val scores = mapOf(
            MissionCategory.SKYDIVE to hits(skyDiveWords) * 3,
            MissionCategory.CODING to hits(codingWords) * 2,
            MissionCategory.REASONING to hits(reasoningWords) * 2,
            MissionCategory.RESEARCH to hits(researchWords) * 2,
            MissionCategory.TOOLS to hits(toolWords) * 2,
            MissionCategory.CREATIVE to hits(creativeWords) * 2
        )
        val best = scores.maxByOrNull { it.value }
        return if (best == null || best.value == 0) MissionCategory.FAST_CHAT else best.key
    }

    fun matchSkills(prompt: String, allSkills: List<SkillDefinition>, category: MissionCategory): List<SkillDefinition> {
        val lower = prompt.lowercase()
        return allSkills.filter { skill ->
            if (!skill.enabled) return@filter false
            val keywordHit = skill.triggerKeywords.any { kw -> kw.isNotBlank() && lower.contains(kw.lowercase()) }
            val catHit = skill.preferredCategory == category
            keywordHit || catHit
        }
    }

    fun resolveTools(
        matchedSkills: List<SkillDefinition>,
        allTools: List<ToolDefinition>,
        includePhoneTools: Boolean
    ): List<ToolDefinition> {
        val enabledTools = allTools.filter { it.enabled }
        val boundIds = matchedSkills.flatMap { it.boundToolIds }.toSet()
        return enabledTools.filter { tool ->
            when {
                includePhoneTools -> true
                !tool.isPhoneAction -> true
                tool.id in boundIds -> true
                tool.id == "tool_phone_open_app" || tool.id == "tool_phone_intent" || tool.id == "tool_device_status" -> true
                else -> false
            }
        }
    }

    fun plan(
        prompt: String,
        readyProviders: List<ApiProviderConfig>,
        allSkills: List<SkillDefinition>,
        allTools: List<ToolDefinition>,
        settings: AppSettings,
        forceSkyDive: Boolean = false
    ): MissionPlan? {
        if (readyProviders.isEmpty()) return null

        val category = classify(prompt, forceSkyDive)
        val matchedSkills = matchSkills(prompt, allSkills, category)
        val activeTools = resolveTools(matchedSkills, allTools, includePhoneTools = forceSkyDive || category == MissionCategory.SKYDIVE)

        val candidates = readyProviders.flatMap { provider ->
            provider.models.filter { it.enabled }.map { model -> provider to model }
        }
        if (candidates.isEmpty()) return null

        // Check manual lock first
        if (settings.routingStrategy == RoutingStrategy.MANUAL &&
            !settings.manualProviderId.isNullOrBlank() &&
            !settings.manualModelId.isNullOrBlank()
        ) {
            val locked = candidates.firstOrNull { (p, m) ->
                p.id == settings.manualProviderId && m.id == settings.manualModelId
            }
            if (locked != null) {
                val (p, m) = locked
                val decision = RouterDecision(
                    providerId = p.id,
                    providerName = p.name,
                    modelId = m.id,
                    modelName = m.displayName,
                    category = category,
                    confidence = 100,
                    rationale = "Locked manually in Vault (${m.displayName}).",
                    activeSkillNames = matchedSkills.map { it.name },
                    activeToolCount = activeTools.size
                )
                return MissionPlan(decision, p, m, matchedSkills, activeTools)
            }
        }

        val needsTools = activeTools.isNotEmpty()
        val scored = candidates.map { (p, m) ->
            val score = scoreCandidate(m, category, settings.routingStrategy, needsTools)
            Triple(p, m, score)
        }.sortedByDescending { it.third }

        val (bestProvider, bestModel, bestScore) = scored.first()
        val confidence = bestScore.coerceIn(55, 99)
        val rationale = buildRationale(bestProvider, bestModel, category, settings.routingStrategy, matchedSkills)

        val decision = RouterDecision(
            providerId = bestProvider.id,
            providerName = bestProvider.name,
            modelId = bestModel.id,
            modelName = bestModel.displayName,
            category = category,
            confidence = confidence,
            rationale = rationale,
            activeSkillNames = matchedSkills.map { it.name },
            activeToolCount = activeTools.size
        )
        return MissionPlan(decision, bestProvider, bestModel, matchedSkills, activeTools)
    }

    private fun scoreCandidate(
        model: AiModelSpec,
        category: MissionCategory,
        strategy: RoutingStrategy,
        needsTools: Boolean
    ): Int {
        val caps = model.capabilities.toSet()
        var score = 0

        // Base strategy weights
        score += when (strategy) {
            RoutingStrategy.FASTEST -> (model.speedScore * 0.75 + model.intelligenceScore * 0.25).toInt()
            RoutingStrategy.CHEAPEST -> ((4 - model.costTier) * 28 + model.intelligenceScore * 0.4 + model.speedScore * 0.15).toInt()
            RoutingStrategy.SMARTEST -> (model.intelligenceScore * 0.9 + model.speedScore * 0.1).toInt()
            RoutingStrategy.AUTO_BEST, RoutingStrategy.MANUAL -> (model.intelligenceScore * 0.55 + model.speedScore * 0.35 + (4 - model.costTier) * 5).toInt()
        }

        // Mission capability bonuses
        when (category) {
            MissionCategory.SKYDIVE -> {
                if (ModelCapability.AUTOMATION in caps) score += 18
                if (ModelCapability.TOOLS in caps) score += 14
                if (ModelCapability.FAST in caps) score += 10
                if (ModelCapability.VISION in caps) score += 5
            }
            MissionCategory.CODING -> {
                if (ModelCapability.CODING in caps) score += 20
                if (ModelCapability.REASONING in caps) score += 10
            }
            MissionCategory.RESEARCH -> {
                if (ModelCapability.RESEARCH in caps) score += 22
                if (ModelCapability.REASONING in caps) score += 8
                if (model.contextK >= 200) score += 6
            }
            MissionCategory.REASONING -> {
                if (ModelCapability.REASONING in caps) score += 24
                score += (model.intelligenceScore / 10)
            }
            MissionCategory.TOOLS -> {
                if (ModelCapability.TOOLS in caps) score += 20
                if (ModelCapability.FAST in caps) score += 6
            }
            MissionCategory.CREATIVE -> {
                score += (model.intelligenceScore / 12)
                if (ModelCapability.CHAT in caps) score += 8
            }
            MissionCategory.FAST_CHAT -> {
                if (ModelCapability.FAST in caps) score += 18
                if (ModelCapability.BUDGET in caps) score += 10
            }
        }

        if (needsTools && ModelCapability.TOOLS !in caps && category != MissionCategory.FAST_CHAT) {
            score -= 10
        }
        return score
    }

    private fun buildRationale(
        provider: ApiProviderConfig,
        model: AiModelSpec,
        category: MissionCategory,
        strategy: RoutingStrategy,
        skills: List<SkillDefinition>
    ): String {
        val reasonCore = when (strategy) {
            RoutingStrategy.FASTEST -> "lowest latency & high speed (${model.speedScore}/100)"
            RoutingStrategy.CHEAPEST -> "best cost-efficiency (tier ${model.costTier})"
            RoutingStrategy.SMARTEST -> "highest intelligence score (${model.intelligenceScore}/100)"
            RoutingStrategy.AUTO_BEST, RoutingStrategy.MANUAL -> when (category) {
                MissionCategory.SKYDIVE -> "best balance of speed & tool automation"
                MissionCategory.CODING -> "strong coding & architecture capability"
                MissionCategory.RESEARCH -> "ideal for synthesis & deep analysis"
                MissionCategory.REASONING -> "strongest reasoning depth"
                MissionCategory.TOOLS -> "reliable structured tool calling"
                MissionCategory.CREATIVE -> "fluent writing & instruction following"
                MissionCategory.FAST_CHAT -> "fast & crisp response profile"
            }
        }
        val skillPart = if (skills.isNotEmpty()) " • Skills: ${skills.joinToString { it.name }}" else ""
        return "Picked ${model.displayName} via ${provider.name} for ${category.label} — $reasonCore$skillPart"
    }
}
