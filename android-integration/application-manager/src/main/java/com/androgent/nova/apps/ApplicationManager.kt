package com.androgent.nova.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

class ApplicationManager(private val context: Context) {
    fun listLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved.map {
            InstalledAppInfo(
                label = it.loadLabel(pm).toString(),
                packageName = it.activityInfo.packageName
            )
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun findByName(query: String): InstalledAppInfo? {
        val q = query.trim().lowercase()
        val apps = listLaunchableApps()
        return apps.firstOrNull { it.label.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(q) }
    }

    fun launchApp(appNameOrPackage: String): ToolResult {
        val pm = context.packageManager
        val direct = pm.getLaunchIntentForPackage(appNameOrPackage)
        val target = if (direct != null) {
            InstalledAppInfo(appNameOrPackage, appNameOrPackage)
        } else {
            findByName(appNameOrPackage)
        } ?: return ToolResult(
            toolName = "open_app",
            success = false,
            message = "App '$appNameOrPackage' is not installed or not visible under Android package visibility rules.",
            errorCode = "APP_NOT_FOUND"
        )

        val launchIntent = pm.getLaunchIntentForPackage(target.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return ToolResult("open_app", false, "No launchable activity for ${target.label}.", errorCode = "NO_LAUNCH_INTENT")

        return runCatching {
            context.startActivity(launchIntent)
            ToolResult(
                toolName = "open_app",
                success = true,
                message = "Launched ${target.label} (${target.packageName}).",
                data = mapOf("package" to target.packageName, "label" to target.label)
            )
        }.getOrElse { ex ->
            ToolResult("open_app", false, "Failed to launch ${target.label}: ${ex.message}", errorCode = "LAUNCH_FAILED")
        }
    }

    fun openDeepLink(uriString: String): ToolResult = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        ToolResult("open_deep_link", true, "Opened link: $uriString")
    }.getOrElse { ex ->
        ToolResult("open_deep_link", false, "Cannot open deep link: ${ex.message}", errorCode = "DEEP_LINK_FAILED")
    }
}

class OpenAppTool(private val manager: ApplicationManager) : LocalTool {
    override val definition = ToolDefinition(
        name = "open_app",
        description = "Launch an installed Android app by name or package ID",
        category = ToolCategory.APP_MANAGEMENT,
        parameters = listOf(
            ToolParameter("app_name", ParameterType.STRING, "Display name or package name of the app")
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val name = arguments["app_name"].orEmpty()
        return manager.launchApp(name)
    }
}

class OpenDeepLinkTool(private val manager: ApplicationManager) : LocalTool {
    override val definition = ToolDefinition(
        name = "open_deep_link",
        description = "Open a supported Android deep link URI",
        category = ToolCategory.APP_MANAGEMENT,
        parameters = listOf(ToolParameter("uri", ParameterType.STRING, "Deep link URI"))
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult =
        manager.openDeepLink(arguments["uri"].orEmpty())
}
