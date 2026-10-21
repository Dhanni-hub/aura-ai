package com.auraai.app.tools.contacts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactDataPolicyTest {
    @Test
    fun contactInputMustHaveAValidNameAndNumber() {
        assertTrue(isValidContactData("Alex Example", "+1 (555) 123-4567"))
        assertFalse(isValidContactData("  ", "+15551234567"))
        assertFalse(isValidContactData("Alex Example", "555-123"))
    }

    @Test
    fun providerSuccessRequiresEveryExpectedOperationAndUri() {
        assertTrue(isContactInsertSuccessful(3, 3, true))
        assertFalse(isContactInsertSuccessful(3, 2, true))
        assertFalse(isContactInsertSuccessful(3, 3, false))
    }

    @Test
    fun permissionFailureAndProviderFailureAreReportedSeparately() {
        assertTrue(contactFailureMessage(ContactFailureKind.PERMISSION).contains("Contacts access"))
        assertTrue(contactFailureMessage(ContactFailureKind.INSERT).contains("couldn't complete"))
    }
}
