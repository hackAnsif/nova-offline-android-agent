package com.androgent.nova

import android.content.Context
import com.androgent.nova.agent.NovaAgentOrchestrator
import com.androgent.nova.apps.ApplicationManager
import com.androgent.nova.apps.OpenAppTool
import com.androgent.nova.apps.OpenDeepLinkTool
import com.androgent.nova.communication.PrepareSmsMessageTool
import com.androgent.nova.communication.PrepareWhatsAppMessageTool
import com.androgent.nova.files.CreateTextFileTool
import com.androgent.nova.files.LocalFileWorkspace
import com.androgent.nova.inference.LlamaCppEngine
import com.androgent.nova.media.OpenCameraTool
import com.androgent.nova.media.OpenGalleryTool
import com.androgent.nova.memory.CreateReminderTool
import com.androgent.nova.memory.LocalMemoryRepository
import com.androgent.nova.memory.NovaMemoryDatabase
import com.androgent.nova.memory.SaveNoteTool
import com.androgent.nova.models.DeviceCapabilityDetector
import com.androgent.nova.models.LocalModelManager
import com.androgent.nova.speech.asr.OfflineAsrManager
import com.androgent.nova.speech.tts.OfflineTtsManager
import com.androgent.nova.speech.wakeword.WakeWordController
import com.androgent.nova.system.CalculatorTool
import com.androgent.nova.system.CreateAlarmTool
import com.androgent.nova.system.CreateCalendarEventTool
import com.androgent.nova.system.CreateTimerTool
import com.androgent.nova.system.OpenSettingsPanelTool
import com.androgent.nova.system.ToggleFlashlightTool
import com.androgent.nova.threed.Generate3DAssetTool
import com.androgent.nova.tools.ToolRegistry
import java.io.File

class AndrogentAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database = NovaMemoryDatabase.getInstance(appContext)
    val memoryRepository = LocalMemoryRepository(database.dao())
    val inferenceEngine = LlamaCppEngine()
    val modelManager = LocalModelManager(File(appContext.filesDir, "models"))
    val fileWorkspace = LocalFileWorkspace(File(appContext.filesDir, "workspace"))
    val applicationManager = ApplicationManager(appContext)
    val capabilities = DeviceCapabilityDetector.detect(appContext)
    val asrManager = OfflineAsrManager(appContext)
    val ttsManager = OfflineTtsManager(appContext)
    val wakeWordController = WakeWordController()

    val toolRegistry = ToolRegistry().apply {
        registerAll(
            OpenAppTool(applicationManager),
            OpenDeepLinkTool(applicationManager),
            PrepareWhatsAppMessageTool(appContext),
            PrepareSmsMessageTool(appContext),
            OpenCameraTool(appContext),
            OpenGalleryTool(appContext),
            CreateTextFileTool(fileWorkspace),
            CreateAlarmTool(appContext),
            CreateTimerTool(appContext),
            CreateCalendarEventTool(appContext),
            ToggleFlashlightTool(appContext),
            OpenSettingsPanelTool(appContext),
            CalculatorTool(),
            SaveNoteTool(memoryRepository),
            CreateReminderTool(memoryRepository),
            Generate3DAssetTool(File(appContext.filesDir, "exports_3d"))
        )
    }

    val agentOrchestrator = NovaAgentOrchestrator(
        registry = toolRegistry,
        inferenceEngine = inferenceEngine,
        memory = memoryRepository
    )

    fun release() {
        asrManager.stopListening()
        ttsManager.release()
    }
}
