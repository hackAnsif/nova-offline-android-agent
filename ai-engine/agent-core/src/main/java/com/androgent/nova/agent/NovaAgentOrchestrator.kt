package com.androgent.nova.agent

import com.androgent.nova.inference.EngineStatus
import com.androgent.nova.inference.OnDeviceInferenceEngine
import com.androgent.nova.tools.StructuredToolCallParser
import com.androgent.nova.tools.ToolCall
import com.androgent.nova.tools.ToolRegistry
import com.androgent.nova.tools.ToolResult
import kotlinx.serialization.Serializable

@Serializable
enum class AgentIntent {
    OPEN_APP,
    SEND_MESSAGE,
    CREATE_ALARM,
    CREATE_TIMER,
    CREATE_NOTE,
    CREATE_REMINDER,
    CREATE_CALENDAR_EVENT,
    GENERATE_3D_MODEL,
    OPEN_MEDIA_OR_CAMERA,
    MANAGE_FILES,
    CALCULATE,
    SYSTEM_SETTINGS,
    FLASHLIGHT,
    VOLUME,
    GENERAL_CHAT,
    UNKNOWN
}

data class InterpretedInput(
    val rawText: String,
    val normalized: String,
    val languageHint: String // "en", "ml", "ml-en"
)

data class IntentAnalysis(
    val intent: AgentIntent,
    val confidence: Float,
    val entities: Map<String, String>
)

data class AgentStep(
    val stepIndex: Int,
    val description: String,
    val toolCall: ToolCall
)

data class ExecutionPlan(
    val summary: String,
    val steps: List<AgentStep>,
    val source: String // "on_device_llm" or "deterministic_offline_router"
)

data class PendingConfirmation(
    val toolCall: ToolCall,
    val prompt: String,
    val planSummary: String
)

data class AgentTraceEntry(
    val component: String,
    val detail: String
)

data class AgentResponse(
    val message: String,
    val intent: AgentIntent,
    val plan: ExecutionPlan?,
    val toolResults: List<ToolResult>,
    val pendingConfirmation: PendingConfirmation? = null,
    val usedLocalLlm: Boolean = false,
    val trace: List<AgentTraceEntry> = emptyList()
)

interface LocalMemoryPort {
    suspend fun recordInteraction(userPrompt: String, assistantReply: String, toolUsed: String?)
    suspend fun recallContextSummary(): String
}

/** 1. Input Interpreter */
class InputInterpreter {
    fun interpret(input: String): InterpretedInput {
        val trimmed = input.trim()
        val hasMalayalamScript = trimmed.any { it in '\u0D00'..'\u0D7F' }
        val hasLatin = trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }
        val manglishMarkers = listOf("thurakku", "tharoo", "set cheyyu", "vekkuka", "ayakkuka", "cheyyu", "open aaku")
        val lower = trimmed.lowercase()
        val lang = when {
            hasMalayalamScript && hasLatin -> "ml-en"
            hasMalayalamScript -> "ml"
            manglishMarkers.any { lower.contains(it) } -> "ml-en"
            else -> "en"
        }
        return InterpretedInput(rawText = trimmed, normalized = lower, languageHint = lang)
    }
}

/** 2 & 3. Intent Recognition + Natural Language Understanding (supports EN, ML, Manglish) */
class IntentRecognizer {
    fun analyze(input: InterpretedInput): IntentAnalysis {
        val t = input.normalized
        val entities = mutableMapOf<String, String>()

        return when {
            // 3D modeling requests
            (t.contains("3d") || t.contains("cup") || t.contains("vase") || t.contains("sphere") ||
                t.contains("cube") || t.contains("cylinder") || t.contains("gear") || t.contains("കപ്പ്")) &&
                (t.contains("create") || t.contains("generate") || t.contains("make") || t.contains("model") || t.contains("ഉണ്ടാക്കുക")) -> {
                val shape = when {
                    t.contains("tea cup") || t.contains("teacup") || t.contains("cup") || t.contains("കപ്പ്") -> "cup"
                    t.contains("vase") -> "vase"
                    t.contains("sphere") || t.contains("ball") -> "sphere"
                    t.contains("cylinder") -> "cylinder"
                    t.contains("gear") || t.contains("mechanical") -> "gear"
                    else -> "cube"
                }
                entities["shape"] = shape
                entities["format"] = if (t.contains("glb") || t.contains("gltf")) "glb" else "obj"
                IntentAnalysis(AgentIntent.GENERATE_3D_MODEL, 0.9f, entities)
            }

            // Messaging (WhatsApp / SMS)
            t.contains("whatsapp") || t.contains("message") || t.contains("sms") || t.contains("സന്ദേശം") || t.contains("ayakkuka") -> {
                val platform = if (t.contains("whatsapp")) "whatsapp" else "sms"
                entities["platform"] = platform
                val sayingMatch = Regex("(?:saying|text|message is|that)\\s+(.+)$", RegexOption.IGNORE_CASE).find(input.rawText)
                if (sayingMatch != null) entities["body"] = sayingMatch.groupValues[1].trim()
                val forMatch = Regex("(?:for|to)\\s+([A-Za-z0-9_ ]+?)(?:\\s+saying|\\s+that|$)", RegexOption.IGNORE_CASE).find(input.rawText)
                if (forMatch != null) entities["recipient"] = forMatch.groupValues[1].trim()
                IntentAnalysis(AgentIntent.SEND_MESSAGE, 0.88f, entities)
            }

            // Alarms
            t.contains("alarm") || t.contains("അലാറം") -> {
                Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(t)?.let { m ->
                    var hour = m.groupValues[1].toIntOrNull() ?: 7
                    val minute = m.groupValues[2].toIntOrNull() ?: 0
                    val ampm = m.groupValues[3].lowercase()
                    if (ampm == "pm" && hour < 12) hour += 12
                    if (ampm == "am" && hour == 12) hour = 0
                    entities["hour"] = hour.toString()
                    entities["minute"] = minute.toString()
                }
                IntentAnalysis(AgentIntent.CREATE_ALARM, 0.9f, entities)
            }

            // Timers
            t.contains("timer") || t.contains("ടൈമർ") -> {
                val mins = Regex("(\\d+)\\s*(?:min|minute|minutes)", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.toIntOrNull()
                val secs = Regex("(\\d+)\\s*(?:sec|second|seconds)", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.toIntOrNull()
                entities["seconds"] = ((mins ?: 0) * 60 + (secs ?: 60)).toString()
                IntentAnalysis(AgentIntent.CREATE_TIMER, 0.9f, entities)
            }

            // Reminders / Calendar
            t.contains("reminder") || t.contains("remind me") || t.contains("ഓർമ്മപ്പെടുത്തൽ") -> {
                entities["title"] = input.rawText.replace(Regex("(?i)(create|set|add)?\\s*(a)?\\s*reminder\\s*(to|for)?"), "").trim()
                    .ifBlank { "Reminder" }
                IntentAnalysis(AgentIntent.CREATE_REMINDER, 0.86f, entities)
            }

            // Notes
            t.contains("note") || t.contains("കുറിപ്പ്") -> {
                entities["content"] = input.rawText.replace(Regex("(?i)(take|create|save|add)?\\s*(a)?\\s*note\\s*:?"), "").trim()
                    .ifBlank { input.rawText }
                IntentAnalysis(AgentIntent.CREATE_NOTE, 0.85f, entities)
            }

            // Flashlight
            t.contains("flashlight") || t.contains("torch") || t.contains("ടോർച്ച്") -> {
                entities["enabled"] = (!(t.contains("off") || t.contains("നിർത്തുക"))).toString()
                IntentAnalysis(AgentIntent.FLASHLIGHT, 0.92f, entities)
            }

            // Settings (Wi-Fi / Bluetooth)
            t.contains("wifi") || t.contains("wi-fi") || t.contains("bluetooth") || t.contains("settings") -> {
                entities["panel"] = when {
                    t.contains("wifi") || t.contains("wi-fi") -> "wifi"
                    t.contains("bluetooth") -> "bluetooth"
                    else -> "settings"
                }
                IntentAnalysis(AgentIntent.SYSTEM_SETTINGS, 0.88f, entities)
            }

            // Camera / Gallery
            t.contains("camera") || t.contains("gallery") || t.contains("photo") || t.contains("ക്യാമറ") -> {
                entities["action"] = if (t.contains("gallery") || t.contains("photo")) "gallery" else "camera"
                IntentAnalysis(AgentIntent.OPEN_MEDIA_OR_CAMERA, 0.87f, entities)
            }

            // Calculator
            t.contains("calculate") || Regex("\\d+\\s*[+\\-*/]\\s*\\d+").containsMatchIn(t) -> {
                entities["expression"] = input.rawText.replace(Regex("(?i)calculate"), "").trim()
                IntentAnalysis(AgentIntent.CALCULATE, 0.9f, entities)
            }

            // Open app (EN / ML / Manglish)
            t.startsWith("open ") || t.contains("launch ") || t.contains("thurakku") || t.contains("തുറക്കൂ") -> {
                val app = input.rawText
                    .replace(Regex("(?i)\\b(open|launch|please|app|thurakku|open aaku|തുറക്കൂ)\\b"), "")
                    .trim()
                if (app.isNotBlank()) entities["app_name"] = app
                IntentAnalysis(AgentIntent.OPEN_APP, 0.85f, entities)
            }

            else -> IntentAnalysis(AgentIntent.GENERAL_CHAT, 0.4f, entities)
        }
    }
}

/** 4, 5, 6. Reasoning + Task Planner + Tool Selection Engine */
class TaskPlanner(private val registry: ToolRegistry) {
    fun buildDeterministicPlan(analysis: IntentAnalysis): ExecutionPlan? {
        val toolCall = when (analysis.intent) {
            AgentIntent.OPEN_APP -> analysis.entities["app_name"]?.let {
                ToolCall("open_app", mapOf("app_name" to it), "Launch requested installed app")
            }
            AgentIntent.SEND_MESSAGE -> {
                val platform = analysis.entities["platform"] ?: "sms"
                val toolName = if (platform == "whatsapp") "prepare_whatsapp_message" else "prepare_sms_message"
                ToolCall(
                    toolName,
                    mapOf(
                        "recipient" to (analysis.entities["recipient"] ?: ""),
                        "message" to (analysis.entities["body"] ?: "Hello")
                    ),
                    "Prepare message for user-confirmed sending"
                )
            }
            AgentIntent.CREATE_ALARM -> ToolCall(
                "create_alarm",
                mapOf(
                    "hour" to (analysis.entities["hour"] ?: "7"),
                    "minute" to (analysis.entities["minute"] ?: "0"),
                    "label" to "ANDROGENT Alarm"
                ),
                "Create alarm via Android AlarmClock intent"
            )
            AgentIntent.CREATE_TIMER -> ToolCall(
                "create_timer",
                mapOf(
                    "seconds" to (analysis.entities["seconds"] ?: "60"),
                    "label" to "ANDROGENT Timer"
                ),
                "Create countdown timer"
            )
            AgentIntent.CREATE_NOTE -> ToolCall(
                "save_note",
                mapOf("content" to (analysis.entities["content"] ?: "")),
                "Save note to local Room database"
            )
            AgentIntent.CREATE_REMINDER -> ToolCall(
                "create_reminder",
                mapOf("title" to (analysis.entities["title"] ?: "Reminder")),
                "Save local reminder"
            )
            AgentIntent.GENERATE_3D_MODEL -> ToolCall(
                "generate_3d_asset",
                mapOf(
                    "shape" to (analysis.entities["shape"] ?: "cup"),
                    "format" to (analysis.entities["format"] ?: "obj")
                ),
                "Generate procedural 3D geometry locally and export"
            )
            AgentIntent.FLASHLIGHT -> ToolCall(
                "toggle_flashlight",
                mapOf("enabled" to (analysis.entities["enabled"] ?: "true")),
                "Toggle device torch"
            )
            AgentIntent.SYSTEM_SETTINGS -> ToolCall(
                "open_settings_panel",
                mapOf("panel" to (analysis.entities["panel"] ?: "settings")),
                "Open authorized Android settings panel"
            )
            AgentIntent.OPEN_MEDIA_OR_CAMERA -> {
                val target = analysis.entities["action"] ?: "camera"
                ToolCall(
                    if (target == "gallery") "open_gallery" else "open_camera",
                    emptyMap(),
                    "Open device $target"
                )
            }
            AgentIntent.CALCULATE -> ToolCall(
                "calculate",
                mapOf("expression" to (analysis.entities["expression"] ?: "")),
                "Evaluate arithmetic expression offline"
            )
            else -> null
        } ?: return null

        if (registry.get(toolCall.toolName) == null) return null
        return ExecutionPlan(
            summary = "Execute ${toolCall.toolName} (${toolCall.reasoning})",
            steps = listOf(AgentStep(1, toolCall.reasoning, toolCall)),
            source = "deterministic_offline_router"
        )
    }
}

/** 7. Permission & Confirmation Manager */
class PermissionManager(private val registry: ToolRegistry) {
    fun requiresConfirmation(call: ToolCall): PendingConfirmation? {
        val def = registry.get(call.toolName)?.definition ?: return null
        if (!def.requiresConfirmation) return null
        val prompt = def.confirmationPromptTemplate
            .ifBlank { "Confirm executing '${def.name}' with ${call.arguments}?" }
            .replace("{args}", call.arguments.entries.joinToString(", ") { "${it.key}=${it.value}" })
        return PendingConfirmation(
            toolCall = call,
            prompt = prompt,
            planSummary = def.description
        )
    }
}

/** 9 & 10. Result Observer & Error Recovery */
class ResultObserver {
    fun summarize(results: List<ToolResult>): String {
        if (results.isEmpty()) return "No actions were executed."
        return results.joinToString("\n") { r ->
            if (r.success) {
                "✓ ${r.message}"
            } else {
                "⚠ ${r.toolName} could not complete: ${r.message}"
            }
        }
    }
}

/**
 * Main 12-component offline autonomous agent orchestrator for ANDROGENT (NOVA).
 */
class NovaAgentOrchestrator(
    private val registry: ToolRegistry,
    private val inferenceEngine: OnDeviceInferenceEngine,
    private val memory: LocalMemoryPort? = null
) {
    private val interpreter = InputInterpreter()
    private val recognizer = IntentRecognizer()
    private val planner = TaskPlanner(registry)
    private val permissionManager = PermissionManager(registry)
    private val observer = ResultObserver()

    suspend fun process(userInput: String, confirmedToolCall: ToolCall? = null): AgentResponse {
        val trace = mutableListOf<AgentTraceEntry>()

        // If user just confirmed a previously gated tool call, execute directly.
        if (confirmedToolCall != null) {
            trace += AgentTraceEntry("PermissionManager", "User confirmed ${confirmedToolCall.toolName}")
            val result = executeValidated(confirmedToolCall, trace)
            val reply = observer.summarize(listOf(result))
            memory?.recordInteraction("Confirmed: ${confirmedToolCall.toolName}", reply, confirmedToolCall.toolName)
            return AgentResponse(
                message = reply,
                intent = AgentIntent.UNKNOWN,
                plan = ExecutionPlan("User-confirmed action", listOf(AgentStep(1, "Execute", confirmedToolCall)), "user_confirmed"),
                toolResults = listOf(result),
                trace = trace
            )
        }

        // 1. Input Interpreter
        val interpreted = interpreter.interpret(userInput)
        trace += AgentTraceEntry("InputInterpreter", "lang=${interpreted.languageHint}")

        // 2 & 3. Intent Recognition / NLU
        val intentAnalysis = recognizer.analyze(interpreted)
        trace += AgentTraceEntry("IntentRecognizer", "intent=${intentAnalysis.intent}, conf=${intentAnalysis.confidence}")

        // 4, 5, 6. Attempt on-device LLM reasoning & structured tool calling when ready
        var plan: ExecutionPlan? = null
        var usedLlm = false
        var llmTextFallback: String? = null

        if (inferenceEngine.status.value == EngineStatus.READY) {
            val memoryCtx = memory?.recallContextSummary().orEmpty()
            val prompt = buildString {
                appendLine("You are ANDROGENT (NOVA), a fully offline Android AI agent.")
                appendLine("Language hint: ${interpreted.languageHint}. Reply concisely.")
                if (memoryCtx.isNotBlank()) appendLine("Memory: $memoryCtx")
                appendLine(registry.buildPromptSchema())
                appendLine("User: ${interpreted.rawText}")
                append("Assistant:")
            }
            val result = inferenceEngine.generate(prompt)
            trace += AgentTraceEntry("InferenceEngine", "status=${result.engineStatus}, ok=${result.success}")
            if (result.success && result.text.isNotBlank()) {
                usedLlm = true
                val parsed = StructuredToolCallParser.parse(result.text)
                if (parsed != null) {
                    plan = ExecutionPlan(
                        summary = "LLM selected ${parsed.toolName}",
                        steps = listOf(AgentStep(1, parsed.reasoning.ifBlank { parsed.toolName }, parsed)),
                        source = "on_device_llm"
                    )
                    trace += AgentTraceEntry("ToolSelectionEngine", "Parsed LLM tool call: ${parsed.toolName}")
                } else {
                    llmTextFallback = result.text.trim()
                }
            }
        }

        // Fallback to deterministic offline tool router for clear device commands
        if (plan == null && llmTextFallback == null) {
            plan = planner.buildDeterministicPlan(intentAnalysis)
            if (plan != null) {
                trace += AgentTraceEntry("TaskPlanner", "Deterministic offline plan: ${plan.summary}")
            }
        }

        if (plan == null) {
            val reply = llmTextFallback ?: buildOfflineStatusReply(intentAnalysis)
            memory?.recordInteraction(userInput, reply, null)
            return AgentResponse(
                message = reply,
                intent = intentAnalysis.intent,
                plan = null,
                toolResults = emptyList(),
                usedLocalLlm = usedLlm,
                trace = trace
            )
        }

        // 7. Check confirmation requirement on first step
        val firstCall = plan.steps.first().toolCall
        val confirmation = permissionManager.requiresConfirmation(firstCall)
        if (confirmation != null) {
            trace += AgentTraceEntry("PermissionManager", "Awaiting confirmation for ${firstCall.toolName}")
            return AgentResponse(
                message = confirmation.prompt,
                intent = intentAnalysis.intent,
                plan = plan,
                toolResults = emptyList(),
                pendingConfirmation = confirmation,
                usedLocalLlm = usedLlm,
                trace = trace
            )
        }

        // 8. Action Execution Engine
        val results = plan.steps.map { step -> executeValidated(step.toolCall, trace) }

        // 9, 10, 11, 12. Result Observer + Error Recovery + Memory + Response Generator
        val reply = observer.summarize(results)
        memory?.recordInteraction(userInput, reply, firstCall.toolName)
        return AgentResponse(
            message = reply,
            intent = intentAnalysis.intent,
            plan = plan,
            toolResults = results,
            usedLocalLlm = usedLlm,
            trace = trace
        )
    }

    private suspend fun executeValidated(call: ToolCall, trace: MutableList<AgentTraceEntry>): ToolResult {
        return when (val v = registry.validateCall(call)) {
            is ToolRegistry.ValidationResult.Invalid -> {
                trace += AgentTraceEntry("ErrorRecovery", "Validation failed: ${v.reason}")
                ToolResult(call.toolName, false, v.reason, errorCode = "VALIDATION_FAILED")
            }
            is ToolRegistry.ValidationResult.Valid -> {
                val res = runCatching { v.tool.execute(call.arguments) }.getOrElse { ex ->
                    trace += AgentTraceEntry("ErrorRecovery", "Exception in ${call.toolName}: ${ex.message}")
                    ToolResult(call.toolName, false, ex.message ?: "Execution error", errorCode = "EXECUTION_ERROR")
                }
                trace += AgentTraceEntry("ResultObserver", "${call.toolName} -> success=${res.success}")
                res
            }
        }
    }

    private fun buildOfflineStatusReply(analysis: IntentAnalysis): String =
        "I am running fully offline (no GGUF LLM currently loaded). " +
            "You can execute device actions right now (e.g. 'open YouTube', 'set alarm 7 am', " +
            "'create a tea cup 3d model', 'take note Buy milk', 'turn on flashlight', " +
            "'open whatsapp and message Rahul saying I will arrive tomorrow'). " +
            "Import a Qwen3 or Gemma 4 GGUF model in Model Manager to enable full open-ended AI conversation. " +
            "(Detected intent: ${analysis.intent.name})"
}
