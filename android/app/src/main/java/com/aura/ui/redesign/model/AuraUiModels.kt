package com.aura.ui.redesign.model // TODO: change to your project's package

import androidx.compose.runtime.Immutable

/*
 * This file is the ONLY seam between the redesigned UI and the rest of Aura.
 * Write a small mapper in your existing code that turns your real state into these models and
 * wires your real callbacks into the *Actions classes. The UI owns no microphone, recogniser,
 * hotword, command, memory or permission logic.
 */

// ───────────────────────── Overlay (the summoned Aura) ─────────────────────────

/**
 * One state at a time. Drive it from Aura's real pipeline – never from decorative flags.
 * Text fields hold what the pipeline actually produced (transcript, message, file name…).
 * The UI invents none of it.
 */
sealed class AuraState {
    object Ready : AuraState()
    object Activating : AuraState()

    /** [levels]: measured mic amplitude 0..1 (oldest→newest). null = unavailable → flat line. Pass a NEW array per update. */
    data class Listening(val partialTranscript: String = "", val levels: FloatArray? = null) : AuraState()

    object Thinking : AuraState()
    data class ReadingScreen(val targetApp: String? = null) : AuraState()
    data class ProcessingFile(val fileName: String? = null) : AuraState()
    data class Confirming(
        val prompt: String,
        val confirmLabel: String = "Confirm",
        val declineLabel: String = "Cancel",
    ) : AuraState()
    data class Executing(val step: String? = null) : AuraState()

    /** Speaking uses a restrained animation unless you later expose real TTS output levels. */
    data class Speaking(val text: String = "") : AuraState()
    data class Success(val message: String = "") : AuraState()
    data class Error(val message: String, val retryable: Boolean = false) : AuraState()
    data class Offline(val message: String? = null) : AuraState()
    data class CompanionActive(
        val paused: Boolean = false,
        val partialTranscript: String = "",
        val levels: FloatArray? = null,
    ) : AuraState()
}

@Immutable
class AuraOverlayActions(
    val onMicClick: () -> Unit = {},
    val onSendText: (String) -> Unit = {},
    val onAttach: () -> Unit = {},
    val onRemoveAttachment: () -> Unit = {},
    val onShowAttachmentText: () -> Unit = {},
    val onSummarizeAttachment: () -> Unit = {},
    /** Cancel the current turn (stop listening / thinking / executing) or stop speaking. */
    val onCancel: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDecline: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onPauseCompanion: () -> Unit = {},
    val onResumeCompanion: () -> Unit = {},
    /** End Companion Mode. */
    val onEndCompanion: () -> Unit = {},
    val onMinimize: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onInputFocusChanged: (Boolean) -> Unit = {},
    /** The only action allowed to leave the overlay for the main Activity. */
    val onOpenSettings: () -> Unit = {},
)

// ───────────────────────── Permissions ─────────────────────────

enum class PermissionId { Microphone, Overlay, Accessibility, UsageAccess }

enum class PermissionStatus {
    Granted,
    NotGranted,
    /** e.g. Accessibility toggled on but the service is disconnected, or Android revoked it. */
    NeedsAttention,
    Unavailable,
}

/** Pass only the permissions your build really uses (e.g. omit UsageAccess if no feature needs it). */
@Immutable
data class PermissionItem(val id: PermissionId, val status: PermissionStatus)

// ───────────────────────── Activation ─────────────────────────

enum class ActivationMethod { Hotword, TapToTalk }

// ───────────────────────── Control centre ─────────────────────────

enum class AuraDestination {
    VoiceActivation, Appearance, Overlay, Accessibility, Permissions,
    UsageFocus, FollowThrough, CompletedTasks,
    Companion, Memory, Automations, About, Welcome, AboutAura, DeveloperDocumentation,
    PrivacyPolicy, TermsOfService, LlmSettings, ScreenReading,
    MemoryPersonalContext, MemoryHistory, MemorySaved, MemoryPrivacy,
    AutomationTriggers, AutomationRoutines, AutomationIntegrations, AutomationHistory,
}

enum class AuraDocument {
    AboutAura,
    DeveloperDocumentation,
    PrivacyPolicy,
    TermsOfService,
}

enum class AuraReadiness { Ready, NeedsSetup, Paused }

/** Optional per-row summary. Rows you leave out still render, with no value text. */
@Immutable
data class AuraRowInfo(
    val value: String? = null,
    val statusPositive: Boolean? = null, // true = green, false = needs attention, null = neutral/accent
    val visible: Boolean = true,
)

@Immutable
data class AuraControlCentreState(
    val readiness: AuraReadiness,
    /** Real explanation, e.g. "Hey Aura and Volume Up are on". Required – never a canned "all good". */
    val readinessDetail: String,
    val rows: Map<AuraDestination, AuraRowInfo> = emptyMap(),
)
