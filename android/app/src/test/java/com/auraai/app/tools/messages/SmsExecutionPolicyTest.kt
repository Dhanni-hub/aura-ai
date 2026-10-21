package com.auraai.app.tools.messages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsExecutionPolicyTest {
    @Test
    fun permissionIsRequestedOnlyForValidConfirmedSms() {
        assertEquals(SmsSendDecision.INVALID, smsSendDecision(false, false))
        assertEquals(SmsSendDecision.PERMISSION_REQUIRED, smsSendDecision(true, false))
        assertEquals(SmsSendDecision.SEND, smsSendDecision(true, true))
    }

    @Test
    fun requestValidationNormalizesNumberAndRejectsUnsafeInput() {
        assertEquals(SmsRequest("+15551234567", "Hello"), validateSmsRequest("+1 (555) 123-4567", "Hello"))
        assertNull(validateSmsRequest("++15551234567", "Hello"))
        assertNull(validateSmsRequest("555-123", "Hello"))
        assertNull(validateSmsRequest("15551234567", "  "))
    }

    @Test
    fun permissionAndExecutionFailuresStayDistinct() {
        assertEquals("I need access to send SMS.", smsFailureMessage(SmsFailureKind.PERMISSION))
        assertEquals("I couldn't complete that.", smsFailureMessage(SmsFailureKind.EXECUTION))
    }
}
