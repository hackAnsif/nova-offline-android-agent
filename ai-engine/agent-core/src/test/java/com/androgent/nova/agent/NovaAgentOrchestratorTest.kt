package com.androgent.nova.agent

import com.androgent.nova.inference.BenchmarkMetrics
import com.androgent.nova.inference.EngineStatus
import com.androgent.nova.inference.InferenceResult
import com.androgent.nova.inference.OnDeviceInferenceEngine
import com.androgent.nova.inference.PerformanceProfile
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolRegistry
import com.androgent.nova.tools.ToolResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaAgentOrchestratorTest {
    private class FakeEngine : OnDeviceInferenceEngine {
        override val status: StateFlow<EngineStatus> = MutableStateFlow(EngineStatus.UNLOADED)
        override val activeModelPath: StateFlow<String?> = MutableStateFlow(null)
        override val activeProfile: StateFlow<PerformanceProfile> = MutableStateFlow(PerformanceProfile.BALANCED)
        override val lastMetrics: StateFlow<BenchmarkMetrics> = MutableStateFlow(BenchmarkMetrics())
        override suspend fun loadModel(modelPath: String, profile: PerformanceProfile) = false
        override suspend fun unloadModel() {}
        override suspend fun generate(prompt: String, maxTokens: Int?, temperature: Float?) =
            InferenceResult("", false, EngineStatus.UNLOADED)
        override fun isNativeBackendAvailable() = false
    }

    @Test
    fun requiresConfirmationForWhatsappMessage() = runTest {
        val registry = ToolRegistry()
        registry.register(object : LocalTool {
            override val definition = ToolDefinition(
                name = "prepare_whatsapp_message",
                description = "Prepare a WhatsApp message",
                category = ToolCategory.COMMUNICATION,
                parameters = listOf(
                    ToolParameter("recipient", ParameterType.STRING, "Recipient", required = false),
                    ToolParameter("message", ParameterType.STRING, "Message", required = true)
                ),
                requiresConfirmation = true,
                confirmationPromptTemplate = "Ready to open WhatsApp with: {args}. Proceed?"
            )
            override suspend fun execute(arguments: Map<String, String>) =
                ToolResult("prepare_whatsapp_message", true, "Prepared WhatsApp composer")
        })

        val orchestrator = NovaAgentOrchestrator(registry, FakeEngine())
        val response = orchestrator.process("Open WhatsApp and prepare a message for Rahul saying I will arrive tomorrow.")
        assertEquals(AgentIntent.SEND_MESSAGE, response.intent)
        assertNotNull(response.pendingConfirmation)

        val confirmed = orchestrator.process("", response.pendingConfirmation!!.toolCall)
        assertTrue(confirmed.toolResults.first().success)
    }

    @Test
    fun recognizesMalayalamAndManglishOpenApp() {
        val interpreter = InputInterpreter()
        val recognizer = IntentRecognizer()
        val analysis = recognizer.analyze(interpreter.interpret("YouTube thurakku"))
        assertEquals(AgentIntent.OPEN_APP, analysis.intent)
        assertEquals("YouTube", analysis.entities["app_name"])
    }
}
