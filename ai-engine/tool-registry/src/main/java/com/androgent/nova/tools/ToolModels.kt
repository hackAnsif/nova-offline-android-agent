package com.androgent.nova.tools

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
enum class ToolCategory {
    APP_MANAGEMENT,
    COMMUNICATION,
    MEDIA,
    FILES,
    SYSTEM,
    MEMORY,
    MODELING_3D,
    INTEGRATION
}

@Serializable
enum class ParameterType {
    STRING,
    INTEGER,
    NUMBER,
    BOOLEAN
}

@Serializable
data class ToolParameter(
    val name: String,
    val type: ParameterType,
    val description: String,
    val required: Boolean = true,
    val enumValues: List<String> = emptyList()
)

@Serializable
data class ToolCall(
    val toolName: String,
    val arguments: Map<String, String> = emptyMap(),
    val reasoning: String = ""
)

@Serializable
data class ToolResult(
    val toolName: String,
    val success: Boolean,
    val message: String,
    val data: Map<String, String> = emptyMap(),
    val errorCode: String? = null,
    val requiresUserAction: Boolean = false
)

@Serializable
data class ToolDefinition(
    val name: String,
    val description: String,
    val category: ToolCategory,
    val parameters: List<ToolParameter> = emptyList(),
    val requiredPermissions: List<String> = emptyList(),
    val requiresConfirmation: Boolean = false,
    val confirmationPromptTemplate: String = "",
    val resultDescription: String = "Structured ToolResult with success, message, and optional data map."
)

interface LocalTool {
    val definition: ToolDefinition
    suspend fun execute(arguments: Map<String, String>): ToolResult
}
