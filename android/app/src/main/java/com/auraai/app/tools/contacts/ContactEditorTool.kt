package com.auraai.app.tools.contacts

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import com.auraai.app.tools.ToolResult

class ContactEditorTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun openAddContactEditor(
        displayName: String,
        phoneNumber: String
    ): ToolResult {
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

            ToolResult.Success(
                "Opened the Contacts editor for $displayName."
            )
        } catch (exception: Exception) {
            ToolResult.Failure(
                "I could not open the Contacts editor."
            )
        }
    }
}