package com.androgent.nova.files

import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult
import java.io.File

/**
 * Scoped-storage-safe local workspace manager inside the app's private filesDir.
 */
class LocalFileWorkspace(private val rootDir: File) {
    init {
        if (!rootDir.exists()) rootDir.mkdirs()
    }

    private fun resolveSafe(relativePath: String): File? {
        val candidate = File(rootDir, relativePath).canonicalFile
        val rootCanonical = rootDir.canonicalFile
        return if (candidate.path.startsWith(rootCanonical.path)) candidate else null
    }

    fun createTextFile(name: String, content: String): ToolResult {
        val safe = resolveSafe(name) ?: return ToolResult("create_text_file", false, "Invalid path.", errorCode = "PATH_TRAVERSAL_BLOCKED")
        safe.parentFile?.mkdirs()
        safe.writeText(content)
        return ToolResult("create_text_file", true, "Saved file '${safe.name}' (${safe.length()} bytes).", mapOf("path" to safe.absolutePath))
    }

    fun searchFiles(query: String): List<File> =
        rootDir.walkTopDown().filter { it.isFile && it.name.contains(query, ignoreCase = true) }.take(25).toList()

    fun createFolder(name: String): ToolResult {
        val safe = resolveSafe(name) ?: return ToolResult("create_folder", false, "Invalid path.", errorCode = "PATH_TRAVERSAL_BLOCKED")
        val ok = safe.mkdirs() || safe.exists()
        return ToolResult("create_folder", ok, if (ok) "Folder ready: ${safe.name}" else "Failed to create folder.")
    }
}

class CreateTextFileTool(private val workspace: LocalFileWorkspace) : LocalTool {
    override val definition = ToolDefinition(
        name = "create_text_file",
        description = "Create a text file inside ANDROGENT's scoped local workspace",
        category = ToolCategory.FILES,
        parameters = listOf(
            ToolParameter("filename", ParameterType.STRING, "File name (e.g. summary.txt)"),
            ToolParameter("content", ParameterType.STRING, "Text content to write")
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult =
        workspace.createTextFile(arguments["filename"].orEmpty(), arguments["content"].orEmpty())
}
