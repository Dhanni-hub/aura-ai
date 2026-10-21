package com.aura.ui.redesign.model // TODO: change to your project's package

import androidx.compose.runtime.Immutable

// All values here must come from Aura's REAL state. The UI shows them and reports user intent
// through the *Actions classes; it never stores, persists or simulates anything.

// ───────────────────────── Voice & Activation ─────────────────────────

enum class HotwordStatus { Listening, NotListening, Unavailable }

@Immutable
data class AuraVoiceSettingsState(
    val activeMethod: ActivationMethod?,
    /** Only methods your build can truly deliver. Others render as unavailable. */
    val availableMethods: Set<ActivationMethod>,
    val hotwordEnabled: Boolean,
    val hotwordStatus: HotwordStatus,
    /** null = wake phrase is not configurable in this build (row is hidden). */
    val wakePhrase: String? = null,
    val voiceResponseOptions: List<String> = emptyList(),
    val voiceResponseIndex: Int = 0,
    val languageOptions: List<String> = emptyList(),
    val languageIndex: Int = 0,
    /** null = not configurable (slider hidden). */
    val longPressMillis: Int? = null,
    val longPressRangeMillis: IntRange = 300..1500,
    val canTestVoice: Boolean = true,
    val defaultAssistantActive: Boolean = false,
    val canRequestDefaultAssistant: Boolean = false,
    val defaultAssistantUnavailableReason: String? = null,
)

@Immutable
class AuraVoiceActions(
    val onSelectMethod: (ActivationMethod) -> Unit = {},
    val onHotwordEnabled: (Boolean) -> Unit = {},
    val onEditWakePhrase: () -> Unit = {},
    val onVoiceResponse: (Int) -> Unit = {},
    val onLanguage: (Int) -> Unit = {},
    val onLongPressMillis: (Int) -> Unit = {},
    val onTestVoice: () -> Unit = {},
    val onRequestDefaultAssistant: () -> Unit = {},
)

// ───────────────────────── Companion Mode ─────────────────────────

const val DEFAULT_END_PHRASE = "That's all, Aura"

enum class CompanionRuntime { Inactive, Active, Paused }

enum class CompanionTimeout(val label: String) {
    Seconds15("15 seconds"), Seconds30("30 seconds"), Minute1("1 minute"), Minutes5("5 minutes"), Never("Never"),
}

@Immutable
data class AuraCompanionState(
    /** The user's preference. NOT the same as running – see [runtime]. */
    val enabled: Boolean,
    /** What the coordinator is actually doing right now. */
    val runtime: CompanionRuntime,
    val timeout: CompanionTimeout,
    val autoResume: Boolean,
    val endPhrase: String,
)

@Immutable
class AuraCompanionActions(
    val onEnabled: (Boolean) -> Unit = {},
    val onStart: () -> Unit = {},
    val onTimeout: (CompanionTimeout) -> Unit = {},
    val onAutoResume: (Boolean) -> Unit = {},
    val onEndPhrase: (String) -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onEnd: () -> Unit = {},
)

// ───────────────────────── Accessibility ─────────────────────────

/** State of AURA'S OWN service – not the global "accessibility is on" flag. */
enum class AccessibilityServiceState { Enabled, EnabledDisconnected, Disabled, DisabledBySystem, Unavailable }

@Immutable
data class AuraAccessibilityState(
    val service: AccessibilityServiceState,
    /** Hide the "Advanced actions" row if your build has none. */
    val advancedActionsAvailable: Boolean = true,
)

@Immutable
class AuraAccessibilityActions(
    val onOpenSystemSettings: () -> Unit = {},
    val onLearnMore: (() -> Unit)? = null,
)

// ───────────────────────── Screen reading ─────────────────────────

enum class ScreenReadStatus { Idle, Reading, Ready, Unavailable, Blocked }
enum class ScreenReadAction(val label: String) { Summarize("Summarize"), Explain("Explain"), KeyPoints("Key points") }

/** Every text field here must be real output of the existing (already privacy-filtered) pipeline. */
@Immutable
data class AuraScreenReadingState(
    val status: ScreenReadStatus = ScreenReadStatus.Idle,
    val targetApp: String? = null,
    val windowCount: Int? = null,
    val elementCount: Int? = null,
    val preview: String? = null,
    val summary: String? = null,
    val defaultMode: ScreenReadDefaultMode = ScreenReadDefaultMode.Full,
    /** Reason shown for Unavailable / Blocked. */
    val detail: String? = null,
    val busyAction: ScreenReadAction? = null,
)

enum class ScreenReadDefaultMode(val label: String) {
    Full("Full"), MainContent("Main"), Headings("Headings"), Links("Links"),
}

@Immutable
class AuraScreenReadingActions(
    val onAction: (ScreenReadAction) -> Unit = {},
    val onFollowUp: (String) -> Unit = {},
    val onStop: () -> Unit = {},
    val onDefaultMode: (ScreenReadDefaultMode) -> Unit = {},
    val onOpenAccessibilitySettings: (() -> Unit)? = null,
)

@Immutable
data class AuraUsageFocusState(
    val usageAccess: PermissionStatus,
    val focusModeEnabled: Boolean,
    val focusModeActive: Boolean,
    val startTime: String = "",
    val endTime: String = "",
)

@Immutable
class AuraUsageFocusActions(
    val onOpenUsageAccess: () -> Unit = {},
    val onFocusModeEnabled: (Boolean) -> Unit = {},
    val onSaveWindow: (String, String) -> Unit = { _, _ -> },
)

// ───────────────────────── Memory, automations, generic lists ─────────────────────────

@Immutable
data class AuraMemoryHubState(
    val personalContext: String? = null,
    val history: String? = null,
    val saved: String? = null,
    val privacy: String? = null,
)

@Immutable
data class AuraAutomationsHubState(
    val triggers: String? = null,
    val routines: String? = null,
    /** false → the row is hidden. Don't show integrations that don't exist. */
    val integrationsSupported: Boolean = false,
    val integrations: String? = null,
    val history: String? = null,
)

@Immutable
data class AuraListItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val meta: String? = null,
    /** non-null → shows an on/off switch (automations, privacy toggles). */
    val enabled: Boolean? = null,
)

sealed class AuraListState {
    object Loading : AuraListState()
    data class Empty(val message: String) : AuraListState()
    data class Error(val message: String) : AuraListState()
    data class Items(val items: List<AuraListItem>) : AuraListState()
}

@Immutable
class AuraItemMenu(val label: String, val destructive: Boolean = false, val onClick: (itemId: String) -> Unit)

@Immutable
class AuraListActions(
    val onItemClick: ((String) -> Unit)? = null,
    val onToggle: ((String, Boolean) -> Unit)? = null,
    val menu: List<AuraItemMenu> = emptyList(),
    val onRetry: () -> Unit = {},
    val addLabel: String? = null,
    val onAdd: (() -> Unit)? = null,
)

// ───────────────────────── About & support ─────────────────────────

@Immutable
data class AuraAboutState(val versionName: String? = null)

/** A null callback hides its row – nothing is shown for links/documents that don't exist. */
@Immutable
class AuraAboutActions(
    val onAbout: (() -> Unit)? = null,
    val onDeveloperDocs: (() -> Unit)? = null,
    val onHelp: (() -> Unit)? = null,
    val onContact: (() -> Unit)? = null,
    val onTerms: (() -> Unit)? = null,
    val onPrivacyPolicy: (() -> Unit)? = null,
    val onFeedback: (() -> Unit)? = null,
)
