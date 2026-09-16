package com.auraai.app.tools.contacts

import android.content.ContentProviderOperation
import android.content.Context
import android.provider.ContactsContract
import com.auraai.app.tools.ToolResult

class DirectContactTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun insertContact(
        displayName: String,
        phoneNumber: String
    ): ToolResult {
        if (displayName.isBlank() || phoneNumber.isBlank()) {
            return ToolResult.Failure("A contact needs both a name and a phone number.")
        }

        val operations = arrayListOf(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                )
                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, displayName)
                .build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                )
                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phoneNumber)
                .withValue(
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                )
                .build()
        )

        return try {
            appContext.contentResolver.applyBatch(
                ContactsContract.AUTHORITY,
                operations
            )
            ToolResult.Success("Contact created for $displayName.")
        } catch (exception: SecurityException) {
            ToolResult.Failure("Contacts permission was denied. Aura did not create the contact.")
        } catch (exception: Exception) {
            ToolResult.Failure("I could not create the contact. Check the contact data and try again.")
        }
    }
}