package com.auraai.app.accessibility

import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibleWindowSelectionTest {
    @Test
    fun selectsTopmostNonAuraApplicationWindow() {
        val windows = listOf(
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 1, "com.example.browser"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 3, "com.auraai.app"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 2, "com.example.mail"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY, 4, "com.example.overlay")
        )

        assertEquals(2, selectTargetAccessibilityWindow(windows, AccessibilityWindowInfo.TYPE_APPLICATION, "com.auraai.app"))
    }

    @Test
    fun refusesAuraAndNonApplicationWindows() {
        val windows = listOf(
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 3, "com.auraai.app"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_SYSTEM, 4, "com.android.systemui"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 1, null)
        )

        assertNull(selectTargetAccessibilityWindow(windows, AccessibilityWindowInfo.TYPE_APPLICATION, "com.auraai.app"))
    }

    @Test
    fun ignoresSystemUiAndKeyboardWindowsEvenWhenReportedAsApplications() {
        val windows = listOf(
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 8, "com.android.systemui"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 9, "com.google.android.inputmethod.latin"),
            AccessibleWindowCandidate(AccessibilityWindowInfo.TYPE_APPLICATION, 2, "com.example.browser")
        )

        assertEquals(2, selectTargetAccessibilityWindow(windows, AccessibilityWindowInfo.TYPE_APPLICATION, "com.auraai.app"))
        assertFalse(isReadableTargetPackage("com.android.systemui", "com.auraai.app"))
        assertFalse(isReadableTargetPackage("com.oppo.inputmethod.latin", "com.auraai.app"))
    }

    @Test
    fun activeRootFallbackRequiresPreviouslyObservedTargetApplication() {
        assertTrue(isSafeActiveRootFallback("com.example.browser", "com.example.browser", "com.auraai.app"))
        assertFalse(isSafeActiveRootFallback("com.auraai.app", "com.example.browser", "com.auraai.app"))
        assertFalse(isSafeActiveRootFallback("com.example.mail", "com.example.browser", "com.auraai.app"))
    }
}
