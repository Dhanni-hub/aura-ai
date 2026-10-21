package com.aura.ui.redesign.app // TODO: change to your project's package

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.rememberAuraReducedMotion
import com.aura.ui.redesign.model.ActivationMethod
import com.aura.ui.redesign.model.AuraDocument
import com.aura.ui.redesign.model.AuraAboutActions
import com.aura.ui.redesign.model.AuraAboutState
import com.aura.ui.redesign.model.AuraAccessibilityActions
import com.aura.ui.redesign.model.AuraAccessibilityState
import com.aura.ui.redesign.model.AuraAutomationsHubState
import com.aura.ui.redesign.model.AuraCompanionActions
import com.aura.ui.redesign.model.AuraCompanionState
import com.aura.ui.redesign.model.AuraControlCentreState
import com.aura.ui.redesign.model.AuraDestination
import com.aura.ui.redesign.model.AuraListActions
import com.aura.ui.redesign.model.AuraListState
import com.aura.ui.redesign.model.AuraMemoryHubState
import com.aura.ui.redesign.model.AuraScreenReadingActions
import com.aura.ui.redesign.model.AuraScreenReadingState
import com.aura.ui.redesign.model.AuraVoiceActions
import com.aura.ui.redesign.model.AuraVoiceSettingsState
import com.aura.ui.redesign.model.AuraUsageFocusActions
import com.aura.ui.redesign.model.AuraUsageFocusState
import com.aura.ui.redesign.model.PermissionId
import com.aura.ui.redesign.model.PermissionItem
import com.aura.ui.redesign.model.PermissionStatus
import com.aura.ui.redesign.screens.AuraAboutScreen
import com.aura.ui.redesign.screens.AuraAccessibilityScreen
import com.aura.ui.redesign.screens.AuraActivationModeScreen
import com.aura.ui.redesign.screens.AuraAppearanceScreen
import com.aura.ui.redesign.screens.AuraAutomationsScreen
import com.aura.ui.redesign.screens.AuraCompanionScreen
import com.aura.ui.redesign.screens.AuraControlCentreScreen
import com.aura.ui.redesign.screens.AuraDocumentScreen
import com.aura.ui.redesign.screens.AuraListScreen
import com.aura.ui.redesign.screens.AuraLlmSettingsScreen
import com.aura.ui.redesign.screens.AuraMemoryScreen
import com.aura.ui.redesign.screens.AuraOverlayPermissionScreen
import com.aura.ui.redesign.screens.AuraPermissionSetupScreen
import com.aura.ui.redesign.screens.AuraPrivacyPermissionsScreen
import com.aura.ui.redesign.screens.AuraScreenReadingScreen
import com.aura.ui.redesign.screens.AuraSplashScreen
import com.aura.ui.redesign.screens.AuraVoiceActivationScreen
import com.aura.ui.redesign.screens.AuraUsageFocusScreen
import com.aura.ui.redesign.screens.AuraWelcomeScreen
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraAppearance
import com.aura.ui.redesign.theme.AuraTheme

/**
 * Everything the Activity UI needs, built from Aura's real state (collectAsState in the Activity,
 * then map into this). The summoned overlay is NOT part of this – it has its own host (AuraOverlayScreen).
 */
@Immutable
data class AuraAppModel(
    val appearance: AuraAppearance,
    val onboardingComplete: Boolean,
    val permissions: List<PermissionItem>,
    val activationAvailable: Set<ActivationMethod>,
    val activationSelected: ActivationMethod?,
    val controlCentre: AuraControlCentreState,
    val voice: AuraVoiceSettingsState,
    val companion: AuraCompanionState,
    val accessibility: AuraAccessibilityState,
    val overlayPermission: PermissionStatus,
    val overlayEnabled: Boolean,
    val usageFocus: AuraUsageFocusState,
    val memoryHub: AuraMemoryHubState = AuraMemoryHubState(),
    val automationsHub: AuraAutomationsHubState = AuraAutomationsHubState(),
    /** Lists for the 8 memory/automation sub-pages, keyed by destination. Missing key = Loading. */
    val lists: Map<AuraDestination, AuraListState> = emptyMap(),
    val about: AuraAboutState = AuraAboutState(),
    val screenReading: AuraScreenReadingState = AuraScreenReadingState(),
)

/** Defaults are no-ops so you can wire screen by screen – but a forgotten callback fails silently, so check the list in README. */
@Immutable
class AuraAppActions(
    val onRequestPermission: (PermissionId) -> Unit = {},
    val onStartListening: () -> Unit = {},
    val onSelectActivation: (ActivationMethod) -> Unit = {},
    val onOnboardingFinished: () -> Unit = {},
    val onOpenPrivacyPolicy: () -> Unit = {},
    val onOpenTerms: () -> Unit = {},
    val onAppearanceChange: (AuraAppearance) -> Unit = {},
    val onOverlayEnabled: (Boolean) -> Unit = {},
    val voice: AuraVoiceActions = AuraVoiceActions(),
    val companion: AuraCompanionActions = AuraCompanionActions(),
    val accessibility: AuraAccessibilityActions = AuraAccessibilityActions(),
    val about: AuraAboutActions = AuraAboutActions(),
    val screenReading: AuraScreenReadingActions = AuraScreenReadingActions(),
    val usageFocus: AuraUsageFocusActions = AuraUsageFocusActions(),
    val listActions: Map<AuraDestination, AuraListActions> = emptyMap(),
    val onLearnMoreOverlay: (() -> Unit)? = null,
    val onPrivacyControls: (() -> Unit)? = null,
    val onPermissionLog: (() -> Unit)? = null,
    /** Called whenever the visible page changes (null = control centre). Use it to load that page's data. */
    val onScreenShown: (AuraDestination?) -> Unit = {},
)

/** model == null means "still loading" → splash. Show it only as long as real startup takes. */
@Composable
fun AuraApp(
    model: AuraAppModel?,
    actions: AuraAppActions,
    modifier: Modifier = Modifier,
    dialogContent: @Composable () -> Unit = {},
) {
    AuraTheme(model?.appearance ?: AuraAppearance()) {
        Box(Modifier.fillMaxSize()) {
            when {
                model == null -> AuraSplashScreen(modifier)
                !model.onboardingComplete -> AuraOnboardingFlow(actions, modifier)
                else -> AuraMainHost(model, actions, modifier)
            }
            dialogContent()
        }
    }
}

// ───────────────────────── Onboarding ─────────────────────────

@Composable
private fun AuraOnboardingFlow(actions: AuraAppActions, modifier: Modifier) {
    var document by rememberSaveable { mutableStateOf<AuraDocument?>(null) }
    BackHandler(enabled = document != null) { document = null }
    if (document == null) {
        AuraWelcomeScreen(
            onGetStarted = actions.onOnboardingFinished,
            onOpenDocument = { document = it },
            modifier = modifier,
        )
    } else {
        AuraDocumentScreen(document = document!!, onBack = { document = null }, modifier = modifier)
    }
}

// ───────────────────────── Main app ─────────────────────────

@Composable
private fun AuraMainHost(model: AuraAppModel, actions: AuraAppActions, modifier: Modifier) {
    val stack = remember { mutableStateListOf<AuraDestination?>(null) } // null = control centre
    val current = stack.last()
    fun go(d: AuraDestination) { if (stack.last() != d) stack.add(d) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun openDocument(document: AuraDocument) { go(document.destination()) }

    BackHandler(enabled = stack.size > 1) { back() }
    LaunchedEffect(current) { actions.onScreenShown(current) }

    val spec: FiniteAnimationSpec<Float> = if (rememberAuraReducedMotion()) snap() else tween(180)
    Crossfade(targetState = current, animationSpec = spec) { d ->
        when (d) {
            null -> AuraControlCentreScreen(model.controlCentre, actions.onStartListening, ::go, modifier)
            AuraDestination.VoiceActivation -> AuraVoiceActivationScreen(model.voice, actions.voice, ::back, modifier)
            AuraDestination.Appearance -> AuraAppearanceScreen(model.appearance, actions.onAppearanceChange, ::back, modifier)
            AuraDestination.Overlay -> AuraOverlayPermissionScreen(
                status = model.overlayPermission,
                onGrant = { actions.onRequestPermission(PermissionId.Overlay) },
                onBack = ::back,
                modifier = modifier,
                overlayEnabled = model.overlayEnabled,
                onOverlayEnabledChange = actions.onOverlayEnabled,
                onLearnMore = actions.onLearnMoreOverlay,
            )
            AuraDestination.Accessibility -> AuraAccessibilityScreen(model.accessibility, actions.accessibility, ::back, modifier)
            AuraDestination.UsageFocus -> AuraUsageFocusScreen(model.usageFocus, actions.usageFocus, ::back, modifier)
            AuraDestination.Permissions -> AuraPrivacyPermissionsScreen(
                permissions = model.permissions,
                onOpen = { id ->
                    when (id) {
                        PermissionId.Overlay -> go(AuraDestination.Overlay)
                        PermissionId.Accessibility -> go(AuraDestination.Accessibility)
                        else -> actions.onRequestPermission(id)
                    }
                },
                onBack = ::back,
                modifier = modifier,
                onPrivacyControls = actions.onPrivacyControls,
                onPermissionLog = actions.onPermissionLog,
            )
            AuraDestination.Companion -> AuraCompanionScreen(model.companion, actions.companion, ::back, modifier)
            AuraDestination.Memory -> AuraMemoryScreen(model.memoryHub, ::go, ::back, modifier)
            AuraDestination.Automations -> AuraAutomationsScreen(model.automationsHub, ::go, ::back, modifier)
            AuraDestination.About -> AuraAboutScreen(
                state = model.about,
                actions = AuraAboutActions(
                    onAbout = { go(AuraDestination.AboutAura) },
                    onDeveloperDocs = { go(AuraDestination.DeveloperDocumentation) },
                    onHelp = actions.about.onHelp,
                    onContact = actions.about.onContact,
                    onTerms = { go(AuraDestination.TermsOfService) },
                    onPrivacyPolicy = { go(AuraDestination.PrivacyPolicy) },
                    onFeedback = actions.about.onFeedback,
                ),
                onBack = ::back,
                onOpenWelcome = { go(AuraDestination.Welcome) },
                modifier = modifier,
            )
            AuraDestination.Welcome -> AuraWelcomeScreen(
                onGetStarted = ::back,
                onOpenDocument = ::openDocument,
                modifier = modifier,
            )
            AuraDestination.AboutAura,
            AuraDestination.DeveloperDocumentation,
            AuraDestination.PrivacyPolicy,
            AuraDestination.TermsOfService -> AuraDocumentScreen(
                document = d.toDocument(),
                onBack = ::back,
                modifier = modifier,
            )
            AuraDestination.LlmSettings -> AuraLlmSettingsScreen(::back, modifier)
            AuraDestination.ScreenReading -> AuraScreenReadingScreen(model.screenReading, actions.screenReading, ::back, modifier)
            AuraDestination.MemoryPersonalContext,
            AuraDestination.MemoryHistory,
            AuraDestination.MemorySaved,
            AuraDestination.MemoryPrivacy,
            AuraDestination.FollowThrough,
            AuraDestination.CompletedTasks,
            AuraDestination.AutomationTriggers,
            AuraDestination.AutomationRoutines,
            AuraDestination.AutomationIntegrations,
            AuraDestination.AutomationHistory -> {
                val dest: AuraDestination = d ?: return@Crossfade
                val (title, subtitle, glyph) = dest.listMeta()
                AuraListScreen(
                    title = title,
                    subtitle = subtitle,
                    state = model.lists[dest] ?: AuraListState.Loading,
                    actions = actions.listActions[dest] ?: AuraListActions(),
                    onBack = ::back,
                    emptyGlyph = glyph,
                    modifier = modifier,
                )
            }
        }
    }
}

private fun AuraDocument.destination(): AuraDestination = when (this) {
    AuraDocument.AboutAura -> AuraDestination.AboutAura
    AuraDocument.DeveloperDocumentation -> AuraDestination.DeveloperDocumentation
    AuraDocument.PrivacyPolicy -> AuraDestination.PrivacyPolicy
    AuraDocument.TermsOfService -> AuraDestination.TermsOfService
}

private fun AuraDestination.toDocument(): AuraDocument = when (this) {
    AuraDestination.AboutAura -> AuraDocument.AboutAura
    AuraDestination.DeveloperDocumentation -> AuraDocument.DeveloperDocumentation
    AuraDestination.PrivacyPolicy -> AuraDocument.PrivacyPolicy
    AuraDestination.TermsOfService -> AuraDocument.TermsOfService
    else -> error("Destination $this is not a documentation page")
}

private fun AuraDestination.listMeta(): Triple<String, String?, AuraGlyph> = when (this) {
    AuraDestination.MemoryPersonalContext -> Triple("Personal Context", "Your preferences and goals", AuraGlyph.Access)
    AuraDestination.MemoryHistory -> Triple("Conversation History", "Keep recent chat history", AuraGlyph.History)
    AuraDestination.MemorySaved -> Triple("Saved Information", "Notes, facts and details", AuraGlyph.Doc)
    AuraDestination.MemoryPrivacy -> Triple("Privacy Controls", "Manage what Aura remembers", AuraGlyph.Lock)
    AuraDestination.FollowThrough -> Triple("Tasks", "Saved on this device. Reminders may be delayed by Android.", AuraGlyph.History)
    AuraDestination.CompletedTasks -> Triple("Completed tasks", "Your finished follow-through", AuraGlyph.History)
    AuraDestination.AutomationTriggers -> Triple("Smart Triggers", "Time, location, device state", AuraGlyph.Bolt)
    AuraDestination.AutomationRoutines -> Triple("Custom Routines", "Multi-step actions", AuraGlyph.Wave)
    AuraDestination.AutomationIntegrations -> Triple("App Integrations", "Connect your favorite apps", AuraGlyph.Overlay)
    AuraDestination.AutomationHistory -> Triple("Automation History", "View recent activity", AuraGlyph.History)
    else -> Triple(name, null, AuraGlyph.Info)
}
