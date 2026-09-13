package com.auraai.app.tools.contacts

import android.content.Context
import android.provider.ContactsContract
import java.util.Locale

class ContactLookupTool(
    context: Context
) {
    private val appContext = context.applicationContext

    fun findPhoneContacts(query: String): List<ContactMatch> {
        val normalizedQuery = query
            .lowercase(Locale.US)
            .trim()
            .replace(Regex("\\s+"), " ")

        if (normalizedQuery.isBlank()) {
            return emptyList()
        }

        val matches = mutableListOf<ContactMatch>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        val selection = """
            ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?
        """.trimIndent()

        val selectionArgs = arrayOf(
            "%$normalizedQuery%"
        )

        val sortOrder =
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        appContext.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val displayNameIndex = cursor.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )

            val phoneNumberIndex = cursor.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            while (cursor.moveToNext()) {
                val displayName = cursor
                    .getString(displayNameIndex)
                    ?.trim()
                    .orEmpty()

                val phoneNumber = cursor
                    .getString(phoneNumberIndex)
                    ?.trim()
                    .orEmpty()

                if (displayName.isNotBlank() && phoneNumber.isNotBlank()) {
                    matches.add(
                        ContactMatch(
                            displayName = displayName,
                            phoneNumber = phoneNumber
                        )
                    )
                }
            }
        }

        return matches
            .distinctBy { match ->
                "${match.displayName.lowercase(Locale.US)}:${match.phoneNumber}"
            }
            .sortedWith(
                compareBy<ContactMatch> { match ->
                    val normalizedName = match.displayName
                        .lowercase(Locale.US)

                    when {
                        normalizedName == normalizedQuery -> 0
                        normalizedName.startsWith(normalizedQuery) -> 1
                        else -> 2
                    }
                }.thenBy { match ->
                    match.displayName.lowercase(Locale.US)
                }
            )
            .take(5)
    }
}