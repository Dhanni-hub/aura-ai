package com.auraai.app.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityEnabledPolicyTest {
    @Test
    fun persistedSettingMustBeGloballyEnabledWithoutRepeatingEnablePrompt() {
        assertTrue(isAccessibilityServiceActuallyEnabled(true, true, false, true))
        assertTrue(isAccessibilityServiceActuallyEnabled(true, true, true, false))
        assertTrue(isAccessibilityServiceActuallyEnabled(true, true, false, false))
        assertFalse(isAccessibilityServiceActuallyEnabled(false, true, true, true))
        assertFalse(isAccessibilityServiceActuallyEnabled(true, false, true, true))
    }
}