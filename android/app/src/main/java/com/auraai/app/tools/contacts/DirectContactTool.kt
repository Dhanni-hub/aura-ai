package com.auraai.app.tools.contacts

import android.content.ContentProviderOperation
import android.content.Context
import android.provider.ContactsContract
import android.util.Log
import com.auraai.app.tools.ToolResult

class DirectContactTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun insertContact(
        displayName: String,
        phoneNumber: String
    ): ToolResult {
        if (!isValidContactData(displayName, phoneNumber)) {
            return ToolResult.Failure("I need a valid contact name and phone number.")
        }
        if (appContext.checkSelfPermission(android.Manifest.permission.WRITE_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.i(TAG, "CONTACT_INSERT status=permission-required operation=applyBatch")
            return ToolResult.Failure(contactFailureMessage(ContactFailureKind.PERMISSION))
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
            val results = appContext.contentResolver.applyBatch(
                ContactsContract.AUTHORITY,
                operations
            )
            if (!isContactInsertSuccessful(operations.size, results.size, results.all { it.uri != null })) {
                Log.w(TAG, "CONTACT_INSERT status=failed operation=applyBatch result=unexpected-provider-result")
                return ToolResult.Failure(contactFailureMessage(ContactFailureKind.INSERT))
            }
            Log.i(TAG, "CONTACT_INSERT status=success operation=applyBatch")
            ToolResult.Success("Contact created for $displayName.")
        } catch (exception: SecurityException) {
            Log.w(TAG, "CONTACT_INSERT status=failed operation=applyBatch exception=${exception.javaClass.simpleName}")
            ToolResult.Failure(contactFailureMessage(ContactFailureKind.PERMISSION))
        } catch (exception: Exception) {
            Log.w(TAG, "CONTACT_INSERT status=failed operation=applyBatch exception=${exception.javaClass.simpleName}")
            ToolResult.Failure(contactFailureMessage(ContactFailureKind.INSERT))
        }
    }

    private companion object {
        const val TAG = "AuraContacts"
    }
}