package com.auraai.app.tools.contacts

internal fun isValidContactData(displayName: String, phoneNumber: String): Boolean {
    val name = displayName.trim()
    val number = phoneNumber.trim()
    val digitCount = number.count(Char::isDigit)
    return name.isNotEmpty() &&
        name.length <= 100 &&
        digitCount in 7..15 &&
        number.matches(Regex("[+0-9(). \\-]+")) &&
        number.count { it == '+' } <= 1 &&
        ('+' !in number || number.startsWith('+'))
}

internal fun isContactInsertSuccessful(
    expectedOperations: Int,
    resultCount: Int,
    allResultsHaveUris: Boolean
): Boolean = expectedOperations > 0 && resultCount == expectedOperations && allResultsHaveUris

internal enum class ContactFailureKind {
    PERMISSION,
    INSERT
}

internal fun contactFailureMessage(kind: ContactFailureKind): String = when (kind) {
    ContactFailureKind.PERMISSION -> "I need Contacts access to create that contact."
    ContactFailureKind.INSERT -> "I couldn't complete that."
}
