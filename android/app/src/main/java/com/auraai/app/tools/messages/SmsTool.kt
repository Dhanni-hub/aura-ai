package com.auraai.app.tools.messages

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsManager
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

    fun sendSms(
        phoneNumber: String,
        message: String
    ): ToolResult {
        val sanitizedNumber = phoneNumber.filter { character ->
            character.isDigit() || character == '+'
        }

        if (sanitizedNumber.isBlank() || message.isBlank()) {
            return ToolResult.Failure("I need both a phone number and a message to send.")
        }

        return try {
            SmsManager.getDefault().sendTextMessage(
                sanitizedNumber,
                null,
                message,
                null,
                null
            )
            ToolResult.Success("Message sent to $phoneNumber.")
        } catch (exception: SecurityException) {
            ToolResult.Failure("SMS permission is required to send this message.")
        } catch (exception: IllegalArgumentException) {
            ToolResult.Failure("The phone number is invalid, so I could not send the message.")
        } catch (exception: Exception) {
            ToolResult.Failure("I could not send the message. Check that a SIM is available and airplane mode is off.")
        }
    }
}