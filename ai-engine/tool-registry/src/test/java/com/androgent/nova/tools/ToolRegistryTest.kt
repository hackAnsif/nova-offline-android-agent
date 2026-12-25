package com.androgent.nova.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    @Test
    fun parsesToolCallTagAndValidatesSchema() {
        val registry = ToolRegistry()
        registry.register(object : LocalTool {
            override val definition = ToolDefinition(
                name = "open_app",
                description = "Launch an installed Android app",
                category = ToolCategory.APP_MANAGEMENT,
                parameters = listOf(
                    ToolParameter("app_name", ParameterType.STRING, "Name of app", required = true)
                )
            )
            override suspend fun execute(arguments: Map<String, String>) =
                ToolResult("open_app", true, "Opened ${arguments["app_name"]}")
        })

        val output = """
            <tool_call>
            {"tool": "open_app", "arguments": {"app_name": "YouTube"}, "reasoning": "User wants to open YouTube"}
            </tool_call>
        """.trimIndent()

        val call = StructuredToolCallParser.parse(output)
        assertNotNull(call)
        assertEquals("open_app", call?.toolName)
        assertEquals("YouTube", call?.arguments?.get("app_name"))

        val validation = registry.validateCall(call!!)
        assertTrue(validation is ToolRegistry.ValidationResult.Valid)
    }

    @Test
    fun blocksShellToolAttempts() {
        val registry = ToolRegistry()
        val result = registry.validateCall(ToolCall("run_shell", mapOf("cmd" to "rm -rf /")))
        assertTrue(result is ToolRegistry.ValidationResult.Invalid)
    }
}
