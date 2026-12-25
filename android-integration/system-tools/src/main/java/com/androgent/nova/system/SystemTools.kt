package com.androgent.nova.system

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult

class CreateAlarmTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "create_alarm",
        description = "Create an alarm using Android's AlarmClock intent",
        category = ToolCategory.SYSTEM,
        parameters = listOf(
            ToolParameter("hour", ParameterType.INTEGER, "Hour 0-23"),
            ToolParameter("minute", ParameterType.INTEGER, "Minute 0-59"),
            ToolParameter("label", ParameterType.STRING, "Alarm label", required = false)
        ),
        requiredPermissions = listOf("com.android.alarm.permission.SET_ALARM")
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val hour = arguments["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = arguments["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val label = arguments["label"].orEmpty().ifBlank { "ANDROGENT Alarm" }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ToolResult(definition.name, true, "Opened alarm setup for %02d:%02d (%s).".format(hour, minute, label))
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Could not set alarm: ${ex.message}", errorCode = "ALARM_ERROR")
        }
    }
}

class CreateTimerTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "create_timer",
        description = "Start a countdown timer via Android's AlarmClock intent",
        category = ToolCategory.SYSTEM,
        parameters = listOf(
            ToolParameter("seconds", ParameterType.INTEGER, "Duration in seconds"),
            ToolParameter("label", ParameterType.STRING, "Timer label", required = false)
        ),
        requiredPermissions = listOf("com.android.alarm.permission.SET_ALARM")
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val seconds = arguments["seconds"]?.toIntOrNull()?.coerceAtLeast(1) ?: 60
        val label = arguments["label"].orEmpty().ifBlank { "ANDROGENT Timer" }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ToolResult(definition.name, true, "Opened timer for ${seconds}s ($label).")
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Could not set timer: ${ex.message}", errorCode = "TIMER_ERROR")
        }
    }
}

class CreateCalendarEventTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "create_calendar_event",
        description = "Open Android Calendar editor with a pre-filled event",
        category = ToolCategory.SYSTEM,
        parameters = listOf(
            ToolParameter("title", ParameterType.STRING, "Event title"),
            ToolParameter("description", ParameterType.STRING, "Notes", required = false)
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, arguments["title"].orEmpty())
            putExtra(CalendarContract.Events.DESCRIPTION, arguments["description"].orEmpty())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ToolResult(definition.name, true, "Opened calendar event editor.")
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Could not open calendar: ${ex.message}", errorCode = "CALENDAR_ERROR")
        }
    }
}

class ToggleFlashlightTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "toggle_flashlight",
        description = "Turn the device rear flashlight on or off",
        category = ToolCategory.SYSTEM,
        parameters = listOf(
            ToolParameter("enabled", ParameterType.BOOLEAN, "true for on, false for off")
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val enable = arguments["enabled"]?.toBooleanStrictOrNull() ?: true
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ToolResult(definition.name, false, "No flashlight hardware detected on this device.", errorCode = "NO_FLASH")
            cm.setTorchMode(cameraId, enable)
            ToolResult(definition.name, true, "Flashlight turned ${if (enable) "ON" else "OFF"}.")
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Could not toggle flashlight: ${ex.message}", errorCode = "FLASH_ERROR")
        }
    }
}

class OpenSettingsPanelTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "open_settings_panel",
        description = "Open authorized Android settings screens (wifi, bluetooth, or general settings)",
        category = ToolCategory.SYSTEM,
        parameters = listOf(
            ToolParameter("panel", ParameterType.STRING, "Target panel", enumValues = listOf("wifi", "bluetooth", "settings"))
        )
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val panel = arguments["panel"]?.lowercase() ?: "settings"
        val action = when (panel) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ToolResult(definition.name, true, "Opened Android $panel settings.")
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Could not open settings: ${ex.message}", errorCode = "SETTINGS_ERROR")
        }
    }
}

/** Safe offline arithmetic expression evaluator (no eval / no JS / no shell). */
object SafeCalculator {
    fun evaluate(expression: String): Double {
        val clean = expression.replace(" ", "")
        var pos = 0
        fun peek(): Char? = if (pos < clean.length) clean[pos] else null
        fun consume(): Char = clean[pos++]

        lateinit var parseExpr: () -> Double
        lateinit var parseTerm: () -> Double
        lateinit var parseFactor: () -> Double

        parseFactor = {
            val ch = peek()
            when {
                ch == '(' -> {
                    consume()
                    val v = parseExpr()
                    require(peek() == ')') { "Missing closing parenthesis" }
                    consume()
                    v
                }
                ch == '-' -> {
                    consume()
                    -parseFactor()
                }
                ch != null && (ch.isDigit() || ch == '.') -> {
                    val start = pos
                    while (peek()?.let { it.isDigit() || it == '.' } == true) consume()
                    clean.substring(start, pos).toDouble()
                }
                else -> throw IllegalArgumentException("Unexpected character near position $pos")
            }
        }

        parseTerm = {
            var left = parseFactor()
            while (peek() == '*' || peek() == '/') {
                val op = consume()
                val right = parseFactor()
                left = if (op == '*') left * right else {
                    require(right != 0.0) { "Division by zero" }
                    left / right
                }
            }
            left
        }

        parseExpr = {
            var left = parseTerm()
            while (peek() == '+' || peek() == '-') {
                val op = consume()
                val right = parseTerm()
                left = if (op == '+') left + right else left - right
            }
            left
        }

        val result = parseExpr()
        require(pos == clean.length) { "Unexpected trailing characters" }
        return result
    }
}

class CalculatorTool : LocalTool {
    override val definition = ToolDefinition(
        name = "calculate",
        description = "Safely evaluate basic arithmetic expressions offline",
        category = ToolCategory.SYSTEM,
        parameters = listOf(ToolParameter("expression", ParameterType.STRING, "Arithmetic expression like (12+8)*3"))
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val expr = arguments["expression"].orEmpty()
        return runCatching {
            val res = SafeCalculator.evaluate(expr)
            val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(res)
            ToolResult(definition.name, true, "$expr = $formatted", mapOf("result" to formatted))
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Invalid expression '$expr': ${ex.message}", errorCode = "CALC_ERROR")
        }
    }
}
