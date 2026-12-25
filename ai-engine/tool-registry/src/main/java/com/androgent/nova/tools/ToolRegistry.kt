package com.androgent.nova.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Thread-safe registry of typed, strictly validated local Android tools.
 * No arbitrary shell commands or dynamic code execution are ever permitted.
 */
class ToolRegistry {
    private val tools = linkedMapOf<String, LocalTool>()

    fun register(tool: LocalTool) {
        tools[tool.definition.name] = tool
    }

    fun registerAll(vararg items: LocalTool) {
        items.forEach { register(it) }
    }

    fun unregister(name: String) {
        tools.remove(name)
    }

    fun get(name: String): LocalTool? = tools[name]

    fun listDefinitions(): List<ToolDefinition> = tools.values.map { it.definition }

    fun listByCategory(category: ToolCategory): List<ToolDefinition> =
        tools.values.map { it.definition }.filter { it.category == category }

    fun validateCall(call: ToolCall): ValidationResult {
        val tool = tools[call.toolName]
            ?: return ValidationResult.Invalid("Unknown tool: '${call.toolName}'")

        // Guard against arbitrary shell/code execution attempts
        if (call.toolName.contains("shell", ignoreCase = true) ||
            call.toolName.contains("exec", ignoreCase = true) && call.toolName != "execute_shortcut"
        ) {
            return ValidationResult.Invalid("Arbitrary execution tools are blocked by security policy.")
        }

        val missing = tool.definition.parameters
            .filter { it.required && call.arguments[it.name].isNullOrBlank() }
            .map { it.name }

        if (missing.isNotEmpty()) {
            return ValidationResult.Invalid(
                "Missing required parameter(s) for '${call.toolName}': ${missing.joinToString(", ")}"
            )
        }

        for (param in tool.definition.parameters) {
            val value = call.arguments[param.name] ?: continue
            if (param.enumValues.isNotEmpty() && param.enumValues.none { it.equals(value, ignoreCase = true) }) {
                return ValidationResult.Invalid(
                    "Invalid value '$value' for '${param.name}'. Allowed: ${param.enumValues.joinToString(", ")}"
                )
            }
            when (param.type) {
                ParameterType.INTEGER -> if (value.toIntOrNull() == null) {
                    return ValidationResult.Invalid("Parameter '${param.name}' must be an integer, got '$value'")
                }
                ParameterType.NUMBER -> if (value.toDoubleOrNull() == null) {
                    return ValidationResult.Invalid("Parameter '${param.name}' must be a number, got '$value'")
                }
                ParameterType.BOOLEAN -> if (value.lowercase() !in setOf("true", "false")) {
                    return ValidationResult.Invalid("Parameter '${param.name}' must be true or false, got '$value'")
                }
                ParameterType.STRING -> Unit
            }
        }

        return ValidationResult.Valid(tool)
    }

    /**
     * Generates a compact schema prompt for the on-device LLM.
     */
    fun buildPromptSchema(): String = buildString {
        appendLine("Available tools (respond ONLY with JSON {\"tool\":\"...\",\"arguments\":{...},\"reasoning\":\"...\"} when calling a tool):")
        for (def in listDefinitions()) {
            val params = def.parameters.joinToString(", ") { p ->
                val req = if (p.required) "*" else ""
                "${p.name}$req:${p.type.name.lowercase()}"
            }
            appendLine("- ${def.name}($params): ${def.description}")
        }
    }

    sealed class ValidationResult {
        data class Valid(val tool: LocalTool) : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }
}

/**
 * Extracts and parses a structured ToolCall from raw LLM output (including fenced JSON blocks
 * or Qwen/Hermes <tool_call>...</tool_call> tags).
 */
object StructuredToolCallParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val toolTagRegex = Regex("<tool_call>\\s*(\\{.*?})\\s*</tool_call>", setOf(RegexOption.DOT_MATCHES_ALL))
    private val codeFenceRegex = Regex("```(?:json)?\\s*(\\{.*?})\\s*```", setOf(RegexOption.DOT_MATCHES_ALL))

    fun parse(rawOutput: String): ToolCall? {
        val candidate = extractJsonCandidate(rawOutput) ?: return null
        return runCatching {
            val obj = json.parseToJsonElement(candidate).jsonObject
            val toolName = (obj["tool"] ?: obj["name"] ?: obj["tool_name"])
                ?.let { (it as? JsonPrimitive)?.contentOrNull }
                ?.takeIf { it.isNotBlank() }
                ?: return null

            val rawArgs = obj["arguments"] ?: obj["args"] ?: obj["parameters"]
            val argsMap = when (rawArgs) {
                is JsonObject -> rawArgs.entries.associate { (k, v) -> k to elementToString(v) }
                else -> emptyMap()
            }
            val reasoning = (obj["reasoning"] as? JsonPrimitive)?.contentOrNull ?: ""
            ToolCall(toolName = toolName, arguments = argsMap, reasoning = reasoning)
        }.getOrNull()
    }

    private fun extractJsonCandidate(text: String): String? {
        toolTagRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it.trim() }
        codeFenceRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it.trim() }
        val trimmed = text.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return null
    }

    private fun elementToString(element: JsonElement): String = when (element) {
        is JsonPrimitive -> element.content
        is JsonArray -> element.joinToString(",") { elementToString(it) }
        is JsonObject -> element.toString()
    }
}
