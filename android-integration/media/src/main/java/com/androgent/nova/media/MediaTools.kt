package com.androgent.nova.media

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolResult

class OpenCameraTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "open_camera",
        description = "Launch the device camera app to capture a photo",
        category = ToolCategory.MEDIA,
        requiredPermissions = listOf("android.permission.CAMERA")
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult = runCatching {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ToolResult(definition.name, true, "Opened device camera.")
    }.getOrElse { ex ->
        ToolResult(definition.name, false, "Could not open camera: ${ex.message}", errorCode = "CAMERA_ERROR")
    }
}

class OpenGalleryTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "open_gallery",
        description = "Open the device gallery to view or select local photos and videos",
        category = ToolCategory.MEDIA
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        ToolResult(definition.name, true, "Opened gallery.")
    }.getOrElse { ex ->
        ToolResult(definition.name, false, "Could not open gallery: ${ex.message}", errorCode = "GALLERY_ERROR")
    }
}
