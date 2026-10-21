package com.auraai.app.activation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

enum class ActivationSource {
    TAP_TO_TALK,
    HOTWORD,
    HARDWARE_KEY,
    VOICE_INTERACTION_SERVICE,
    QUICK_SETTINGS,
    NOTIFICATION,
    COMPANION_MODE,
    FALLBACK
}

data class ActivationSupport(
    val source: ActivationSource,
    val available: Boolean,
    val reason: String = ""
)

class ActivationManager(private val context: Context) {
    fun availableSources(): List<ActivationSupport> {
        val packageManager = context.packageManager
        return listOf(
            ActivationSupport(
                source = ActivationSource.TAP_TO_TALK,
                available = true,
                reason = "In-app Tap to Talk activation uses the production Aura runtime."
            ),
            ActivationSupport(
                source = ActivationSource.HOTWORD,
                available = true,
                reason = "Hotword capture is the default activation path when enabled."
            ),
            ActivationSupport(
                source = ActivationSource.HARDWARE_KEY,
                available = hasHardwareAssistantShortcut(packageManager),
                reason = "Hardware assistant key support varies by OEM and Android build."
            ),
            ActivationSupport(
                source = ActivationSource.VOICE_INTERACTION_SERVICE,
                available = hasVoiceInteractionService(packageManager),
                reason = "System voice assistant integration is available only on supported devices."
            ),
            ActivationSupport(
                source = ActivationSource.QUICK_SETTINGS,
                available = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N,
                reason = "Quick Settings tile support is available on Android 7.0+ when enabled by the user."
            ),
            ActivationSupport(
                source = ActivationSource.NOTIFICATION,
                available = true,
                reason = "Notification-driven fallback is available whenever the app is active."
            ),
            ActivationSupport(
                source = ActivationSource.FALLBACK,
                available = true,
                reason = "In-app fallback activation remains available as a safe last resort."
            )
        )
    }

    fun isAvailable(source: ActivationSource): Boolean =
        availableSources().any { it.source == source && it.available }

    fun preferredSource(): ActivationSource =
        availableSources().firstOrNull { it.available }?.source ?: ActivationSource.FALLBACK

    fun currentSource(): ActivationSource = preferredSource()

    companion object {
        fun supportedSources(): List<ActivationSupport> = listOf(
            ActivationSupport(
                source = ActivationSource.TAP_TO_TALK,
                available = true,
                reason = "In-app Tap to Talk activation uses the production Aura runtime."
            ),
            ActivationSupport(
                source = ActivationSource.HOTWORD,
                available = true,
                reason = "Hotword capture is the default activation path."
            ),
            ActivationSupport(
                source = ActivationSource.HARDWARE_KEY,
                available = false,
                reason = "Direct hardware trigger support depends on OEM implementation."
            ),
            ActivationSupport(
                source = ActivationSource.VOICE_INTERACTION_SERVICE,
                available = false,
                reason = "System assistant integration depends on the device and Android version."
            ),
            ActivationSupport(
                source = ActivationSource.QUICK_SETTINGS,
                available = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N,
                reason = "Android 7.0+ exposes Quick Settings entry points for assistant activation."
            ),
            ActivationSupport(
                source = ActivationSource.NOTIFICATION,
                available = true,
                reason = "Notifications can trigger a safe fallback path when the app is active."
            ),
            ActivationSupport(
                source = ActivationSource.FALLBACK,
                available = true,
                reason = "The in-app activation path is always available as a last resort."
            )
        )

        fun defaultPreferredSource(): ActivationSource = ActivationSource.HOTWORD
    }

    private fun hasHardwareAssistantShortcut(packageManager: PackageManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        return packageManager.queryIntentActivities(
            Intent(Intent.ACTION_ASSIST),
            PackageManager.MATCH_DEFAULT_ONLY
        ).isNotEmpty()
    }

    private fun hasVoiceInteractionService(packageManager: PackageManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return false
        val assistIntent = Intent(Intent.ACTION_ASSIST)
        if (packageManager.resolveActivity(assistIntent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
            return true
        }
        return packageManager.queryIntentServices(
            Intent("android.service.voice.VoiceInteractionService"),
            PackageManager.MATCH_DEFAULT_ONLY
        ).isNotEmpty()
    }
}
