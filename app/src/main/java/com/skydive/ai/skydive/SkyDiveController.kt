package com.skydive.ai.skydive

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.skydive.ai.ai.AiClient
import com.skydive.ai.ai.ChatTurn
import com.skydive.ai.ai.MissionRouter
import com.skydive.ai.core.PendingApproval
import com.skydive.ai.core.RouterDecision
import com.skydive.ai.core.SkyDiveStatus
import com.skydive.ai.core.SkyDiveStep
import com.skydive.ai.core.WorkspaceRepository
import com.skydive.ai.tools.PhoneActions
import com.skydive.ai.tools.ToolExecutor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

data class SkyDiveState(
    val status: SkyDiveStatus = SkyDiveStatus.IDLE,
    val goal: String = "",
    val activeDecision: RouterDecision? = null,
    val currentBanner: String = "Standing by for command",
    val stepIndex: Int = 0,
    val maxSteps: Int = 20,
    val dryRun: Boolean = false,
    val steps: List<SkyDiveStep> = emptyList(),
    val pendingApproval: PendingApproval? = null,
    val finalSummary: String = ""
)

class SkyDiveController(
    private val context: Context,
    private val repo: WorkspaceRepository,
    private val aiClient: AiClient,
    private val toolExecutor: ToolExecutor,
    private val phone: PhoneActions,
    val voice: VoiceController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var missionJob: Job? = null

    @Volatile
    private var paused = false
    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    private val _state = MutableStateFlow(SkyDiveState())
    val state: StateFlow<SkyDiveState> = _state.asStateFlow()

    fun startMission(goal: String, dryRunOverride: Boolean? = null) {
        val cleanGoal = goal.trim()
        if (cleanGoal.isEmpty()) return
        stopMission()

        val settings = repo.settings.value
        val dryRun = dryRunOverride ?: settings.skyDiveDryRunDefault
        val ready = repo.readyProviders()
        val plan = MissionRouter.plan(
            prompt = cleanGoal,
            readyProviders = ready,
            allSkills = repo.skills.value,
            allTools = repo.tools.value,
            settings = settings,
            forceSkyDive = true
        )

        if (plan == null) {
            _state.value = SkyDiveState(
                status = SkyDiveStatus.FAILED,
                goal = cleanGoal,
                currentBanner = "No AI API configured",
                finalSummary = "Add at least one API key in the Vault tab so SkyDive can think and control your phone.",
                steps = listOf(
                    SkyDiveStep(1, phase = "ERROR", thought = "No ready provider found", actionLabel = "Missing API Key", success = false)
                )
            )
            return
        }

        paused = false
        val maxSteps = settings.skyDiveMaxSteps.coerceIn(3, 50)
        _state.value = SkyDiveState(
            status = SkyDiveStatus.RUNNING,
            goal = cleanGoal,
            activeDecision = plan.decision,
            currentBanner = if (dryRun) "Dry-run simulation active" else "Launching SkyDive autopilot...",
            stepIndex = 0,
            maxSteps = maxSteps,
            dryRun = dryRun,
            steps = emptyList()
        )

        startForegroundService(showOverlay = settings.skyDiveShowOverlay)

        missionJob = scope.launch {
            val apiKey = repo.getProviderApiKey(plan.provider.id)
            val toolMap = plan.activeTools.associateBy { it.name }
            val systemPrompt = buildSkyDiveSystemPrompt(
                basePersona = settings.systemPersona,
                skillNotes = plan.matchedSkills.joinToString("\n\n") { "### ${it.name}\n${it.instructions}" },
                dryRun = dryRun,
                maxSteps = maxSteps
            )
            val recentObservations = mutableListOf<String>()

            try {
                for (step in 1..maxSteps) {
                    waitIfPaused()
                    updateBanner(step, "Sensing screen state...")

                    val screenSnapshot = if (SkyDiveAccessibilityService.isConnected) {
                        SkyDiveAccessibilityService.instance?.captureScreenTree(maxNodes = 85).orEmpty()
                    } else if (dryRun) {
                        "APP: com.skydive.ai (Dry-Run Simulation — Accessibility not connected)"
                    } else {
                        "Accessibility Service is OFF. You can still use phone_open_app, phone_intent, device_status, http_request, memory_save, and calculator — or inform the user to enable Accessibility for tapping/typing."
                    }

                    val deviceSnap = phone.getDeviceStatus(includeApps = step == 1)

                    addStep(
                        SkyDiveStep(
                            stepNumber = step,
                            phase = "SENSE",
                            thought = "Captured active screen (${screenSnapshot.lineSequence().count()} lines)",
                            actionLabel = if (SkyDiveAccessibilityService.isConnected) "Screen Snapshot" else "Status Snapshot",
                            detail = screenSnapshot.take(240)
                        )
                    )

                    updateBanner(step, "Thinking (${plan.model.displayName})...")

                    val prompt = buildStepPrompt(
                        goal = cleanGoal,
                        step = step,
                        maxSteps = maxSteps,
                        deviceStatus = deviceSnap,
                        screenTree = screenSnapshot,
                        history = recentObservations
                    )

                    val llmRes = aiClient.chat(
                        provider = plan.provider,
                        apiKey = apiKey,
                        modelId = plan.model.id,
                        systemPrompt = systemPrompt,
                        turns = listOf(ChatTurn.User(prompt)),
                        tools = plan.activeTools,
                        temperature = 0.2,
                        maxTokens = 1024
                    )

                    val response = llmRes.getOrElse { err ->
                        addStep(SkyDiveStep(step, phase = "ERROR", thought = err.message ?: "LLM failed", actionLabel = "API Error", success = false))
                        finish(SkyDiveStatus.FAILED, "Model error: ${err.message}")
                        return@launch
                    }

                    // If model called no tools, treat its reply as mission completion
                    if (response.toolCalls.isEmpty()) {
                        val summary = response.text.ifBlank { "Mission completed." }
                        addStep(SkyDiveStep(step, phase = "DONE", thought = summary, actionLabel = "Complete"))
                        if (settings.skyDiveSpeakResponses) voice.speak(summary)
                        finish(SkyDiveStatus.COMPLETED, summary)
                        return@launch
                    }

                    // Execute requested tool call(s)
                    for (tc in response.toolCalls) {
                        waitIfPaused()
                        val toolDef = toolMap[tc.name]
                        if (toolDef == null) {
                            val errMsg = "Tool '${tc.name}' is not available."
                            recentObservations.add("Step $step: tried unavailable tool '${tc.name}'.")
                            addStep(SkyDiveStep(step, phase = "ERROR", thought = errMsg, actionLabel = tc.name, success = false))
                            continue
                        }

                        // Safety confirmation gate for sensitive actions
                        if (!dryRun && settings.skyDiveConfirmSensitive && (toolDef.requiresConfirmation || isSensitiveCall(tc.name, tc.argumentsJson, settings.sensitiveKeywords))) {
                            val approved = requestUserApproval(
                                actionName = tc.name,
                                summary = "Allow SkyDive to run ${tc.name}?",
                                reason = "Matched sensitive-action safety guardrail",
                                argsJson = tc.argumentsJson
                            )
                            if (!approved) {
                                recentObservations.add("Step $step: User DENIED '${tc.name}' with ${tc.argumentsJson}.")
                                addStep(SkyDiveStep(step, phase = "GUARD", thought = "User blocked sensitive action", actionLabel = "Blocked: ${tc.name}", detail = tc.argumentsJson, success = false))
                                continue
                            }
                        }

                        updateBanner(step, "Acting: ${tc.name}...")
                        val trace = toolExecutor.execute(toolDef, tc.argumentsJson, dryRun = dryRun)
                        val thoughtLine = response.text.trim().ifBlank { "Executing ${tc.name}" }
                        addStep(
                            SkyDiveStep(
                                stepNumber = step,
                                phase = "ACT",
                                thought = thoughtLine.take(180),
                                actionLabel = "${tc.name} (${trace.durationMs}ms)",
                                detail = "${tc.argumentsJson}\n→ ${trace.resultSummary.take(260)}",
                                success = trace.success
                            )
                        )
                        recentObservations.add("Step $step: ${tc.name}(${tc.argumentsJson}) -> ${trace.resultSummary.take(300)}")
                    }

                    delay(settings.skyDiveStepDelayMs.coerceIn(250L, 4000L))
                }

                finish(SkyDiveStatus.COMPLETED, "Reached max step budget ($maxSteps steps). Review the log to continue if needed.")
            } catch (_: kotlinx.coroutines.CancellationException) {
                finish(SkyDiveStatus.STOPPED, "SkyDive stopped by user.")
            } catch (e: Exception) {
                finish(SkyDiveStatus.FAILED, "Unexpected error: ${e.message}")
            }
        }
    }

    private fun isSensitiveCall(toolName: String, argsJson: String, keywords: List<String>): Boolean {
        val blob = "$toolName $argsJson".lowercase()
        return keywords.any { kw -> kw.isNotBlank() && blob.contains(kw.lowercase()) }
    }

    private suspend fun requestUserApproval(
        actionName: String,
        summary: String,
        reason: String,
        argsJson: String
    ): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        approvalDeferred = deferred
        _state.value = _state.value.copy(
            status = SkyDiveStatus.AWAITING_APPROVAL,
            currentBanner = "Approval needed: $actionName",
            pendingApproval = PendingApproval(
                actionName = actionName,
                summary = summary,
                reason = reason,
                argsJson = argsJson
            )
        )
        if (repo.settings.value.skyDiveSpeakResponses) {
            voice.speak("Approval needed before running $actionName.")
        }
        val approved = deferred.await()
        approvalDeferred = null
        _state.value = _state.value.copy(
            status = if (paused) SkyDiveStatus.PAUSED else SkyDiveStatus.RUNNING,
            pendingApproval = null
        )
        return approved
    }

    fun resolveApproval(approved: Boolean) {
        approvalDeferred?.complete(approved)
    }

    fun togglePause() {
        val current = _state.value.status
        if (current == SkyDiveStatus.RUNNING) {
            paused = true
            _state.value = _state.value.copy(status = SkyDiveStatus.PAUSED, currentBanner = "Paused by user")
        } else if (current == SkyDiveStatus.PAUSED) {
            paused = false
            _state.value = _state.value.copy(status = SkyDiveStatus.RUNNING, currentBanner = "Resuming autopilot...")
        }
    }

    fun stopMission() {
        paused = false
        approvalDeferred?.complete(false)
        approvalDeferred = null
        missionJob?.cancel()
        missionJob = null
        stopForegroundService()
        if (_state.value.status == SkyDiveStatus.RUNNING ||
            _state.value.status == SkyDiveStatus.PAUSED ||
            _state.value.status == SkyDiveStatus.AWAITING_APPROVAL
        ) {
            _state.value = _state.value.copy(
                status = SkyDiveStatus.STOPPED,
                currentBanner = "Emergency Stop engaged",
                pendingApproval = null
            )
        }
    }

    fun clearLog() {
        if (_state.value.status == SkyDiveStatus.RUNNING) return
        _state.value = SkyDiveState(maxSteps = repo.settings.value.skyDiveMaxSteps, dryRun = repo.settings.value.skyDiveDryRunDefault)
    }

    private suspend fun waitIfPaused() {
        while (paused) {
            delay(200)
        }
    }

    private fun addStep(step: SkyDiveStep) {
        val cur = _state.value
        _state.value = cur.copy(
            stepIndex = step.stepNumber,
            steps = cur.steps + step
        )
    }

    private fun updateBanner(step: Int, text: String) {
        _state.value = _state.value.copy(stepIndex = step, currentBanner = text)
    }

    private fun finish(status: SkyDiveStatus, summary: String) {
        _state.value = _state.value.copy(
            status = status,
            currentBanner = when (status) {
                SkyDiveStatus.COMPLETED -> "Mission complete"
                SkyDiveStatus.STOPPED -> "Stopped"
                SkyDiveStatus.FAILED -> "Mission failed"
                else -> status.name
            },
            finalSummary = summary,
            pendingApproval = null
        )
        stopForegroundService()
    }

    private fun startForegroundService(showOverlay: Boolean) {
        runCatching {
            val intent = Intent(context, SkyDiveForegroundService::class.java).apply {
                action = SkyDiveForegroundService.ACTION_START
                putExtra(SkyDiveForegroundService.EXTRA_OVERLAY, showOverlay)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun stopForegroundService() {
        runCatching {
            val intent = Intent(context, SkyDiveForegroundService::class.java).apply {
                action = SkyDiveForegroundService.ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private fun buildSkyDiveSystemPrompt(
        basePersona: String,
        skillNotes: String,
        dryRun: Boolean,
        maxSteps: Int
    ): String = buildString {
        appendLine(basePersona)
        appendLine("\n## SkyDive Autonomous Phone Mode")
        appendLine("You are piloting the user's Android phone step-by-step (max $maxSteps steps).")
        if (dryRun) {
            appendLine("DRY-RUN MODE IS ON: actions are simulated so explain clearly what you would do.")
        }
        appendLine("- Take ONE or TWO focused tool calls per turn, then wait to inspect the updated screen.")
        appendLine("- Prefer phone_open_app or phone_intent for fast jumps (e.g., open Settings, set alarm, web search).")
        appendLine("- Use phone_tap, phone_type, phone_scroll, phone_nav when navigating inside an app.")
        appendLine("- When the user's goal is completely achieved (or cannot be done further without user action), respond with plain text summarizing the result and do NOT call any tools.")
        if (skillNotes.isNotBlank()) {
            appendLine("\n## Active Skills")
            appendLine(skillNotes)
        }
    }

    private fun buildStepPrompt(
        goal: String,
        step: Int,
        maxSteps: Int,
        deviceStatus: String,
        screenTree: String,
        history: List<String>
    ): String = buildString {
        appendLine("USER GOAL: $goal")
        appendLine("STEP: $step / $maxSteps")
        appendLine("DEVICE: $deviceStatus")
        if (history.isNotEmpty()) {
            appendLine("\nRECENT ACTIONS:")
            history.takeLast(8).forEach { appendLine("- $it") }
        }
        appendLine("\nCURRENT SCREEN LAYOUT:")
        appendLine(screenTree.take(3600))
        appendLine("\nDecide the next tool call, or reply with plain text if finished.")
    }
}
