package com.auraai.app.tools.messages

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsManager
import com.auraai.app.tools.ToolResult

internal data class SmsRequest(val phoneNumber: String, val message: String)

internal fun validateSmsRequest(phoneNumber: String, message: String): SmsRequest? {
    val trimmedNumber = phoneNumber.trim()
    val digits = trimmedNumber.count(Char::isDigit)
    if (digits !in 7..15 ||
        !trimmedNumber.matches(Regex("[+0-9(). \\-]+")) ||
        trimmedNumber.count { it == '+' } > 1 ||
        ('+' in trimmedNumber && !trimmedNumber.startsWith('+')) ||
        message.isBlank()
    ) return null

    val normalizedNumber = trimmedNumber.filter(Char::isDigit).let { digitsOnly ->
        if (trimmedNumber.startsWith('+')) "+$digitsOnly" else digitsOnly
    }
    return SmsRequest(normalizedNumber, message)
}

internal enum class SmsSendDecision {
    INVALID,
    PERMISSION_REQUIRED,
    SEND
}

internal fun smsSendDecision(requestIsValid: Boolean, hasPermission: Boolean): SmsSendDecision = when {
    !requestIsValid -> SmsSendDecision.INVALID
    !hasPermission -> SmsSendDecision.PERMISSION_REQUIRED
    else -> SmsSendDecision.SEND
}

internal enum class SmsFailureKind {
    PERMISSION,
    INVALID_ARGUMENT,
    EXECUTION
}

internal fun smsFailureMessage(kind: SmsFailureKind): String = when (kind) {
    SmsFailureKind.PERMISSION -> "I need access to send SMS."
    SmsFailureKind.INVALID_ARGUMENT -> "I need a valid phone number and message to send."
    SmsFailureKind.EXECUTION -> "I couldn't complete that."
}

class SmsTool(
    context: Context,
    private val permissionCheck: (Context) -> Boolean = {
        it.checkSelfPermission(android.Manifest.permission.SEND_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    },
    private val sendTextMessage: (String, String) -> Unit = { phoneNumber, message ->
        SmsManager.getDefault().sendTextMessage(phoneNumber, null, message, null, null)
    }
) {
    private val appContext = context.applicationContext

    fun openSmsComposer(
        phoneNumber: String,
        message: String
    ): ToolResult {
        val request = validateSmsRequest(phoneNumber, message)
            ?: return ToolResult.Failure("I need a valid phone number and message to open an SMS draft.")

        val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${request.phoneNumber}")
            putExtra("sms_body", request.message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(smsIntent)
            ToolResult.Success("Opened an SMS draft for ${request.phoneNumber}.")
        } catch (exception: Exception) {
            ToolResult.Failure("I couldn't open an SMS app on this device.")
        }
    }

    fun sendSms(
        phoneNumber: String,
        message: String
    ): ToolResult {
        val request = validateSmsRequest(phoneNumber, message)
        when (smsSendDecision(request != null, permissionCheck(appContext))) {
            SmsSendDecision.INVALID ->
                return ToolResult.Failure("I need a valid phone number and message to send.")
            SmsSendDecision.PERMISSION_REQUIRED ->
                return ToolResult.Failure("I need access to send SMS.")
            SmsSendDecision.SEND -> Unit
        }

        val validated = requireNotNull(request)
        return try {
            sendTextMessage(validated.phoneNumber, validated.message)
            ToolResult.Success("Message sent to ${validated.phoneNumber}.")
        } catch (exception: SecurityException) {
            ToolResult.Failure(smsFailureMessage(SmsFailureKind.PERMISSION))
        } catch (exception: IllegalArgumentException) {
            ToolResult.Failure(smsFailureMessage(SmsFailureKind.INVALID_ARGUMENT))
        } catch (exception: Exception) {
            ToolResult.Failure(smsFailureMessage(SmsFailureKind.EXECUTION))
        }
    }
}
