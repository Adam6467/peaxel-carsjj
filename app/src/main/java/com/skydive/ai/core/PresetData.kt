package com.skydive.ai.core

object PresetData {

    fun defaultModelsFor(preset: ProviderPresetKind): List<AiModelSpec> = when (preset) {
        ProviderPresetKind.OPENAI -> listOf(
            AiModelSpec(
                id = "gpt-4o",
                displayName = "GPT-4o",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.VISION, ModelCapability.TOOLS, ModelCapability.CODING, ModelCapability.AUTOMATION),
                intelligenceScore = 92, speedScore = 82, costTier = 2, contextK = 128
            ),
            AiModelSpec(
                id = "gpt-4o-mini",
                displayName = "GPT-4o mini",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.TOOLS, ModelCapability.BUDGET, ModelCapability.VISION),
                intelligenceScore = 78, speedScore = 95, costTier = 1, contextK = 128
            ),
            AiModelSpec(
                id = "o3-mini",
                displayName = "o3-mini",
                capabilities = listOf(ModelCapability.REASONING, ModelCapability.CODING, ModelCapability.TOOLS),
                intelligenceScore = 94, speedScore = 74, costTier = 2, contextK = 200
            )
        )
        ProviderPresetKind.ANTHROPIC -> listOf(
            AiModelSpec(
                id = "claude-sonnet-4-20250514",
                displayName = "Claude Sonnet 4",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.CODING, ModelCapability.REASONING, ModelCapability.TOOLS, ModelCapability.VISION, ModelCapability.AUTOMATION),
                intelligenceScore = 95, speedScore = 80, costTier = 2, contextK = 200
            ),
            AiModelSpec(
                id = "claude-3-5-haiku-20241022",
                displayName = "Claude 3.5 Haiku",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.TOOLS, ModelCapability.BUDGET),
                intelligenceScore = 80, speedScore = 94, costTier = 1, contextK = 200
            )
        )
        ProviderPresetKind.GEMINI -> listOf(
            AiModelSpec(
                id = "gemini-2.5-flash",
                displayName = "Gemini 2.5 Flash",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.VISION, ModelCapability.TOOLS, ModelCapability.AUTOMATION, ModelCapability.BUDGET),
                intelligenceScore = 88, speedScore = 94, costTier = 1, contextK = 1000
            ),
            AiModelSpec(
                id = "gemini-2.5-pro",
                displayName = "Gemini 2.5 Pro",
                capabilities = listOf(ModelCapability.REASONING, ModelCapability.CODING, ModelCapability.VISION, ModelCapability.TOOLS, ModelCapability.RESEARCH, ModelCapability.AUTOMATION),
                intelligenceScore = 96, speedScore = 76, costTier = 2, contextK = 1000
            )
        )
        ProviderPresetKind.OPENROUTER -> listOf(
            AiModelSpec(
                id = "anthropic/claude-sonnet-4",
                displayName = "Claude Sonnet 4 (OR)",
                capabilities = listOf(ModelCapability.CODING, ModelCapability.REASONING, ModelCapability.TOOLS, ModelCapability.AUTOMATION),
                intelligenceScore = 95, speedScore = 79, costTier = 2, contextK = 200
            ),
            AiModelSpec(
                id = "google/gemini-2.5-flash",
                displayName = "Gemini 2.5 Flash (OR)",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.TOOLS, ModelCapability.BUDGET, ModelCapability.AUTOMATION),
                intelligenceScore = 88, speedScore = 92, costTier = 1, contextK = 1000
            ),
            AiModelSpec(
                id = "deepseek/deepseek-chat",
                displayName = "DeepSeek V3 (OR)",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.CODING, ModelCapability.BUDGET, ModelCapability.TOOLS),
                intelligenceScore = 89, speedScore = 84, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.GROQ -> listOf(
            AiModelSpec(
                id = "llama-3.3-70b-versatile",
                displayName = "Llama 3.3 70B",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.TOOLS, ModelCapability.BUDGET),
                intelligenceScore = 83, speedScore = 99, costTier = 1, contextK = 128
            ),
            AiModelSpec(
                id = "llama-3.1-8b-instant",
                displayName = "Llama 3.1 8B Instant",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.BUDGET),
                intelligenceScore = 66, speedScore = 100, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.DEEPSEEK -> listOf(
            AiModelSpec(
                id = "deepseek-chat",
                displayName = "DeepSeek Chat (V3)",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.CODING, ModelCapability.TOOLS, ModelCapability.BUDGET),
                intelligenceScore = 89, speedScore = 83, costTier = 1, contextK = 128
            ),
            AiModelSpec(
                id = "deepseek-reasoner",
                displayName = "DeepSeek Reasoner (R1)",
                capabilities = listOf(ModelCapability.REASONING, ModelCapability.CODING, ModelCapability.RESEARCH),
                intelligenceScore = 94, speedScore = 64, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.MISTRAL -> listOf(
            AiModelSpec(
                id = "mistral-large-latest",
                displayName = "Mistral Large",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.CODING, ModelCapability.TOOLS),
                intelligenceScore = 86, speedScore = 80, costTier = 2, contextK = 128
            ),
            AiModelSpec(
                id = "mistral-small-latest",
                displayName = "Mistral Small",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.BUDGET, ModelCapability.TOOLS),
                intelligenceScore = 76, speedScore = 93, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.XAI -> listOf(
            AiModelSpec(
                id = "grok-3",
                displayName = "Grok 3",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.REASONING, ModelCapability.RESEARCH, ModelCapability.TOOLS),
                intelligenceScore = 93, speedScore = 79, costTier = 2, contextK = 128
            ),
            AiModelSpec(
                id = "grok-3-mini",
                displayName = "Grok 3 Mini",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.REASONING, ModelCapability.BUDGET),
                intelligenceScore = 83, speedScore = 92, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.TOGETHER -> listOf(
            AiModelSpec(
                id = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
                displayName = "Llama 3.3 70B Turbo",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.BUDGET, ModelCapability.TOOLS),
                intelligenceScore = 82, speedScore = 94, costTier = 1, contextK = 128
            )
        )
        ProviderPresetKind.PERPLEXITY -> listOf(
            AiModelSpec(
                id = "sonar-pro",
                displayName = "Sonar Pro (Web)",
                capabilities = listOf(ModelCapability.RESEARCH, ModelCapability.CHAT),
                intelligenceScore = 87, speedScore = 82, costTier = 2, contextK = 200
            )
        )
        ProviderPresetKind.OLLAMA -> listOf(
            AiModelSpec(
                id = "llama3.2",
                displayName = "Llama 3.2 (Local)",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.FAST, ModelCapability.BUDGET, ModelCapability.TOOLS),
                intelligenceScore = 72, speedScore = 80, costTier = 1, contextK = 32
            )
        )
        ProviderPresetKind.CUSTOM -> listOf(
            AiModelSpec(
                id = "default",
                displayName = "Custom Model",
                capabilities = listOf(ModelCapability.CHAT, ModelCapability.TOOLS),
                intelligenceScore = 75, speedScore = 75, costTier = 1, contextK = 64
            )
        )
    }

    fun initialProviders(): List<ApiProviderConfig> = listOf(
        providerFromPreset(ProviderPresetKind.GEMINI, id = "preset_gemini"),
        providerFromPreset(ProviderPresetKind.OPENAI, id = "preset_openai"),
        providerFromPreset(ProviderPresetKind.ANTHROPIC, id = "preset_anthropic"),
        providerFromPreset(ProviderPresetKind.OPENROUTER, id = "preset_openrouter"),
        providerFromPreset(ProviderPresetKind.GROQ, id = "preset_groq"),
        providerFromPreset(ProviderPresetKind.DEEPSEEK, id = "preset_deepseek")
    )

    fun providerFromPreset(preset: ProviderPresetKind, id: String = newId()): ApiProviderConfig = ApiProviderConfig(
        id = id,
        name = preset.displayName,
        preset = preset,
        protocol = preset.protocol,
        baseUrl = preset.defaultBaseUrl,
        hasApiKey = false,
        requiresApiKey = preset != ProviderPresetKind.OLLAMA,
        enabled = true,
        models = defaultModelsFor(preset)
    )

    fun initialSkills(): List<SkillDefinition> = listOf(
        SkillDefinition(
            id = "skill_phone_operator",
            name = "Phone Operator",
            category = "SkyDive",
            description = "Autonomously navigate Android apps, tap UI nodes, type text, scroll, and confirm sensitive steps.",
            instructions = """
                You are controlling an Android phone via SkyDive Accessibility tools.
                1. Always inspect the current screen layout first before guessing UI coordinates.
                2. Prefer direct intents (phone_open_app, phone_intent) over slow manual home-screen navigation.
                3. After every action, verify the new screen state before moving forward.
                4. Never tap Pay, Purchase, Delete, Uninstall, or Send on a real message without checking with the safety gate.
                5. Finish with a brief, clear summary of what was accomplished.
            """.trimIndent(),
            triggerKeywords = listOf("open", "phone", "app", "settings", "scroll", "tap", "click", "call", "alarm", "timer", "message", "whatsapp", "skydive", "turn on", "turn off"),
            preferredCategory = MissionCategory.SKYDIVE,
            boundToolIds = listOf(
                "tool_phone_open_app", "tool_phone_intent", "tool_phone_screen_read",
                "tool_phone_tap", "tool_phone_type", "tool_phone_scroll", "tool_phone_nav",
                "tool_device_status"
            ),
            isBuiltIn = true
        ),
        SkillDefinition(
            id = "skill_code_architect",
            name = "Code Architect",
            category = "Engineering",
            description = "Write clean, production-grade Kotlin, Python, JS/TS, shell scripts, and debug complex architectures.",
            instructions = """
                Provide complete, runnable, idiomatic code with concise architectural notes.
                Watch for null-safety, security pitfalls, and edge cases.
                Avoid placeholder TODO stubs when asked for an implementation.
            """.trimIndent(),
            triggerKeywords = listOf("code", "kotlin", "python", "javascript", "typescript", "bug", "error", "api", "script", "refactor", "app", "build", "sql", "regex"),
            preferredCategory = MissionCategory.CODING,
            isBuiltIn = true
        ),
        SkillDefinition(
            id = "skill_researcher",
            name = "Deep Researcher",
            category = "Intel",
            description = "Break down topics systematically, call configured HTTP tools when helpful, and synthesize crisp briefs.",
            instructions = """
                Structure research briefings with: Executive Summary, Key Findings (bullets), Trade-offs/Risks, and Recommended Next Action.
                Use http_request or custom API tools when real-time data is needed and clearly distinguish verified facts from assumptions.
            """.trimIndent(),
            triggerKeywords = listOf("research", "compare", "analyze", "report", "find", "lookup", "best", "pros", "cons", "summarize", "news"),
            preferredCategory = MissionCategory.RESEARCH,
            boundToolIds = listOf("tool_http_request", "tool_memory_save", "tool_memory_search"),
            isBuiltIn = true
        ),
        SkillDefinition(
            id = "skill_executive_assistant",
            name = "Executive Assistant",
            category = "Productivity",
            description = "Remember personal notes, draft crisp messages, calculate figures, and automate daily routines.",
            instructions = """
                Save important user facts, lists, or follow-ups to persistent memory using memory_save.
                Keep drafted emails and messages concise, polite, and ready to send.
                Use the calculator tool for any exact arithmetic.
            """.trimIndent(),
            triggerKeywords = listOf("remember", "note", "save", "todo", "list", "draft", "email", "reply", "calculate", "budget", "schedule", "plan"),
            preferredCategory = MissionCategory.TOOLS,
            boundToolIds = listOf("tool_memory_save", "tool_memory_search", "tool_calculator", "tool_clipboard_get", "tool_clipboard_set"),
            isBuiltIn = true
        )
    )

    fun initialTools(): List<ToolDefinition> = listOf(
        ToolDefinition(
            id = "tool_phone_open_app",
            name = "phone_open_app",
            description = "Launch any installed Android app by its name (e.g. Chrome, YouTube, Settings, Spotify) or package name.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"app":{"type":"string","description":"App name or package ID"}},"required":["app"]}"""
        ),
        ToolDefinition(
            id = "tool_phone_intent",
            name = "phone_intent",
            description = "Trigger an Android system intent: open_url, web_search, dial, sms_draft, set_alarm, set_timer, share_text, or open_settings.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"action":{"type":"string","enum":["open_url","web_search","dial","sms_draft","set_alarm","set_timer","share_text","open_settings"]},"target":{"type":"string","description":"URL, query, phone number, settings page, or seconds"},"text":{"type":"string","description":"Optional message body or alarm label"}},"required":["action"]}"""
        ),
        ToolDefinition(
            id = "tool_phone_screen_read",
            name = "phone_screen_read",
            description = "Read the active screen's interactive UI elements (text, labels, view IDs, coordinates) via SkyDive AccessibilityService.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{}}"""
        ),
        ToolDefinition(
            id = "tool_phone_tap",
            name = "phone_tap",
            description = "Tap an element on screen by visible text/content-description OR by exact screen x,y pixel coordinates.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"text":{"type":"string","description":"Text or content description of element to tap"},"x":{"type":"integer","description":"X pixel coordinate if tapping by coordinates"},"y":{"type":"integer","description":"Y pixel coordinate if tapping by coordinates"}}}"""
        ),
        ToolDefinition(
            id = "tool_phone_type",
            name = "phone_type",
            description = "Enter text into the currently focused input field or a matching editable field on screen.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"text":{"type":"string","description":"Text to type"},"target_hint":{"type":"string","description":"Optional label/hint of the text field"},"submit":{"type":"boolean","description":"Whether to press search/enter after typing"}},"required":["text"]}"""
        ),
        ToolDefinition(
            id = "tool_phone_scroll",
            name = "phone_scroll",
            description = "Scroll or swipe the current screen in a direction (down, up, left, right).",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"direction":{"type":"string","enum":["down","up","left","right"]}},"required":["direction"]}"""
        ),
        ToolDefinition(
            id = "tool_phone_nav",
            name = "phone_nav",
            description = "Perform a global Android navigation action: back, home, recents, notifications, or quick_settings.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"action":{"type":"string","enum":["back","home","recents","notifications","quick_settings"]}},"required":["action"]}"""
        ),
        ToolDefinition(
            id = "tool_device_status",
            name = "device_status",
            description = "Get live phone status: battery %, charging state, network type, current time/date, and list of installed apps.",
            kind = ToolKind.BUILTIN,
            isPhoneAction = true,
            parametersSchemaJson = """{"type":"object","properties":{"include_apps":{"type":"boolean","description":"Set true to list installed launchable app names"}}}"""
        ),
        ToolDefinition(
            id = "tool_http_request",
            name = "http_request",
            description = "Send an HTTP/REST API request (GET, POST, PUT, DELETE) to any URL or webhook and return the response.",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{"url":{"type":"string"},"method":{"type":"string","enum":["GET","POST","PUT","DELETE","PATCH"]},"body":{"type":"string"},"headers":{"type":"object","additionalProperties":{"type":"string"}}},"required":["url"]}"""
        ),
        ToolDefinition(
            id = "tool_memory_save",
            name = "memory_save",
            description = "Save a note, preference, list, or fact into SkyDive AI's persistent on-device memory.",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{"title":{"type":"string"},"content":{"type":"string"}},"required":["title","content"]}"""
        ),
        ToolDefinition(
            id = "tool_memory_search",
            name = "memory_search",
            description = "Search saved notes and facts in SkyDive AI's persistent on-device memory.",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{"query":{"type":"string"}},"required":["query"]}"""
        ),
        ToolDefinition(
            id = "tool_calculator",
            name = "calculator",
            description = "Safely evaluate arithmetic expressions like (125 * 1.15) + 42 / 2 or sqrt(144).",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{"expression":{"type":"string"}},"required":["expression"]}"""
        ),
        ToolDefinition(
            id = "tool_clipboard_get",
            name = "clipboard_get",
            description = "Read the current text stored on the Android clipboard.",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{}}"""
        ),
        ToolDefinition(
            id = "tool_clipboard_set",
            name = "clipboard_set",
            description = "Copy text directly to the Android clipboard.",
            kind = ToolKind.BUILTIN,
            parametersSchemaJson = """{"type":"object","properties":{"text":{"type":"string"}},"required":["text"]}"""
        )
    )
}
