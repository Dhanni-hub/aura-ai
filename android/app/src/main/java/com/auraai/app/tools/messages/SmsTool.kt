package com.auraai.app.tools.messages

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.auraai.app.tools.ToolResult

class SmsTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openSmsComposer(
        phoneNumber: String,
        message: String
    ): ToolResult {
        val sanitizedNumber = phoneNumber.filter { character ->
            character.isDigit() || character == '+'
        }

        if (sanitizedNumber.isBlank() || message.isBlank()) {
            return ToolResult.Failure(
                "I need both a phone number and a message to open an SMS draft."
            )
        }

        val smsIntent = Intent(
            Intent.ACTION_SENDTO
        ).apply {
            data = Uri.parse(
                "smsto:$sanitizedNumber"
            )
            putExtra(
                "sms_body",
                message
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(smsIntent)

            ToolResult.Success(
                "Opened an SMS draft for $phoneNumber."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open an SMS app on this device."
            )
        }
    }
}