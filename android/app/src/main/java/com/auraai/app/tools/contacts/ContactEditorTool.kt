package com.auraai.app.tools.contacts

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import android.util.Log
import com.auraai.app.tools.ToolResult

class ContactEditorTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openAddContactEditor(
        displayName: String,
        phoneNumber: String
    ): ToolResult {
        if (!isValidContactData(displayName, phoneNumber)) {
            return ToolResult.Failure("I need a valid contact name and phone number.")
        }
        val intent = Intent(
            ContactsContract.Intents.Insert.ACTION
        ).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE

            putExtra(
                ContactsContract.Intents.Insert.NAME,
                displayName
            )

            putExtra(
                ContactsContract.Intents.Insert.PHONE,
                phoneNumber
            )

            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)
            Log.i(TAG, "CONTACT_EDITOR status=opened operation=startActivity")
            ToolResult.Success(
                "Opened the Contacts editor for $displayName."
            )
        } catch (exception: RuntimeException) {
            Log.w(TAG, "CONTACT_EDITOR status=failed operation=startActivity exception=${exception.javaClass.simpleName}")
            ToolResult.Failure("I couldn't complete that.")
        }
    }

    private companion object {
        const val TAG = "AuraContacts"
    }
}