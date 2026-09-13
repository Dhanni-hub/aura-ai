package com.auraai.app.tools.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.auraai.app.tools.ToolResult

class CallTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun placeCall(phoneNumber: String): ToolResult {
        val normalizedNumber = phoneNumber
            .filter { character ->
                character.isDigit() || character == '+'
            }

        if (normalizedNumber.isBlank()) {
            return ToolResult.Failure(
                "I could not use that phone number."
            )
        }

        if (isEmergencyNumber(normalizedNumber)) {
            return openDialerForEmergencyNumber(normalizedNumber)
        }

        val callIntent = Intent(
            Intent.ACTION_CALL,
            Uri.parse("tel:$normalizedNumber")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(callIntent)

            ToolResult.Success(
                "Calling $phoneNumber."
            )
        } catch (exception: SecurityException) {
            ToolResult.Failure(
                "Phone-call permission is required to place calls directly."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not place the call."
            )
        }
    }

    private fun openDialerForEmergencyNumber(
        phoneNumber: String
    ): ToolResult {
        val dialIntent = Intent(
            Intent.ACTION_DIAL,
            Uri.parse("tel:$phoneNumber")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(dialIntent)

            ToolResult.Success(
                "Opened the dialer for emergency number $phoneNumber."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open the phone dialer."
            )
        }
    }

    private fun isEmergencyNumber(phoneNumber: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }

        return digits in setOf(
            "112",
            "911",
            "999",
            "000",
            "101",
            "102",
            "103",
            "199"
        )
    }
}