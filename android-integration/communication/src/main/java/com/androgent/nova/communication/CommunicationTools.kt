package com.androgent.nova.communication

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.androgent.nova.tools.LocalTool
import com.androgent.nova.tools.ParameterType
import com.androgent.nova.tools.ToolCategory
import com.androgent.nova.tools.ToolDefinition
import com.androgent.nova.tools.ToolParameter
import com.androgent.nova.tools.ToolResult

/**
 * Communication tools strictly use user-confirmed Android composer intents.
 * ANDROGENT never silently sends messages or claims a message was sent.
 */
class PrepareWhatsAppMessageTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "prepare_whatsapp_message",
        description = "Open WhatsApp with a pre-filled draft message for user review and sending",
        category = ToolCategory.COMMUNICATION,
        parameters = listOf(
            ToolParameter("recipient", ParameterType.STRING, "Recipient name or phone number", required = false),
            ToolParameter("message", ParameterType.STRING, "Draft message text", required = true)
        ),
        requiresConfirmation = true,
        confirmationPromptTemplate = "Ready to open WhatsApp to draft this message ({args}). You will tap Send yourself in WhatsApp. Proceed?"
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val message = arguments["message"].orEmpty()
        val recipient = arguments["recipient"].orEmpty()
        val encoded = Uri.encode(message)

        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val resolved = whatsappIntent.resolveActivity(context.packageManager)
        return if (resolved != null) {
            runCatching {
                context.startActivity(whatsappIntent)
                ToolResult(
                    toolName = definition.name,
                    success = true,
                    message = "Opened WhatsApp composer with draft message${if (recipient.isNotBlank()) " for $recipient" else ""}. Please select the contact if prompted and tap Send manually.",
                    data = mapOf("draft" to message, "recipient" to recipient),
                    requiresUserAction = true
                )
            }.getOrElse { ex ->
                ToolResult(definition.name, false, "Failed to open WhatsApp: ${ex.message}", errorCode = "WHATSAPP_LAUNCH_ERROR")
            }
        } else {
            val fallback = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:?body=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val smsOk = runCatching { context.startActivity(fallback); true }.getOrDefault(false)
            ToolResult(
                toolName = definition.name,
                success = smsOk,
                message = if (smsOk) {
                    "WhatsApp is not installed. Opened SMS composer with your draft instead."
                } else {
                    "WhatsApp is not installed and no messaging composer was available."
                },
                requiresUserAction = smsOk
            )
        }
    }
}

class PrepareSmsMessageTool(private val context: Context) : LocalTool {
    override val definition = ToolDefinition(
        name = "prepare_sms_message",
        description = "Open the Android SMS compose screen with a pre-filled draft message",
        category = ToolCategory.COMMUNICATION,
        parameters = listOf(
            ToolParameter("recipient", ParameterType.STRING, "Phone number or recipient label", required = false),
            ToolParameter("message", ParameterType.STRING, "SMS text body", required = true)
        ),
        requiresConfirmation = true,
        confirmationPromptTemplate = "Ready to open SMS composer with: {args}. You will confirm sending inside your SMS app. Proceed?"
    )

    override suspend fun execute(arguments: Map<String, String>): ToolResult {
        val recipient = arguments["recipient"].orEmpty().filter { it.isDigit() || it == '+' }
        val message = arguments["message"].orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$recipient")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ToolResult(
                toolName = definition.name,
                success = true,
                message = "Opened SMS composer with your draft. Sending requires your confirmation inside the messaging app.",
                requiresUserAction = true
            )
        }.getOrElse { ex ->
            ToolResult(definition.name, false, "Unable to open SMS composer: ${ex.message}", errorCode = "SMS_INTENT_ERROR")
        }
    }
}
