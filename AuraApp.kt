package com.aura.ui.app // TODO: change to your project's package

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import com.aura.ui.components.AuraGlyph
import com.aura.ui.model.ActivationMethod
import com.aura.ui.model.AuraAboutActions
import com.aura.ui.model.AuraAboutState
import com.aura.ui.model.AuraAccessibilityActions
import com.aura.ui.model.AuraAccessibilityState
import com.aura.ui.model.AuraAutomationsHubState
import com.aura.ui.model.AuraCompanionActions
import com.aura.ui.model.AuraCompanionState
import com.aura.ui.model.AuraControlCentreState
import com.aura.ui.model.AuraDestination
import com.aura.ui.model.AuraListActions
import com.aura.ui.model.AuraListState
import com.aura.ui.model.AuraMemoryHubState
import com.aura.ui.model.AuraScreenReadingActions
import com.aura.ui.model.AuraScreenReadingState
import com.aura.ui.model.AuraVoiceActions
import com.aura.ui.model.AuraVoiceSettingsState
import com.aura.ui.model.PermissionId
import com.aura.ui.model.PermissionItem
import com.aura.ui.model.PermissionStatus
import com.aura.ui.screens.AuraAboutScreen
import com.aura.ui.screens.AuraAccessibilityScreen
import com.aura.ui.screens.AuraActivationModeScreen
import com.aura.ui.screens.AuraAppearanceScreen
import com.aura.ui.screens.AuraAutomationsScreen
import com.aura.ui.screens.AuraCompanionScreen
import com.aura.ui.screens.AuraControlCentreScreen
import com.aura.ui.screens.AuraListScreen
import com.aura.ui.screens.AuraLlmSettingsScreen
import com.aura.ui.screens.AuraMemoryScreen
import com.aura.ui.screens.AuraOverlayPermissionScreen
import com.aura.ui.screens.AuraPermissionSetupScreen
import com.aura.ui.screens.AuraPrivacyPermissionsScreen
import com.aura.ui.screens.AuraScreenReadingScreen
import com.aura.ui.screens.AuraSplashScreen
import com.aura.ui.screens.AuraVoiceActivationScreen
import com.aura.ui.screens.AuraWelcomeScreen
import com.aura.ui.theme.Aura
import com.aura.ui.theme.AuraAppearance
import com.aura.ui.theme.AuraTheme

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
    val onSelectActivation: (ActivationMethod) -> Unit = {},
    val onOnboardingFinished: () -> Unit = {},
    val onOpenPrivacyPolicy: () -> Unit = {},
    val onOpenTerms: () -> Unit = {},
    val onAppearanceChange: (AuraAppearance) -> Unit = {},
    val voice: AuraVoiceActions = AuraVoiceActions(),
    val companion: AuraCompanionActions = AuraCompanionActions(),
    val accessibility: AuraAccessibilityActions = AuraAccessibilityActions(),
    val about: AuraAboutActions = AuraAboutActions(),
    val screenReading: AuraScreenReadingActions = AuraScreenReadingActions(),
    val listActions: Map<AuraDestination, AuraListActions> = emptyMap(),
    val onLearnMoreOverlay: (() -> Unit)? = null,
    val onPrivacyControls: (() -> Unit)? = null,
    val onPermissionLog: (() -> Unit)? = null,
    /** Called whenever the visible page changes (null = control centre). Use it to load that page's data. */
    val onScreenShown: (AuraDestination?) -> Unit = {},
)

/** model == null means "still loading" → splash. Show it only as long as real startup takes. */
@Composable
fun AuraApp(model: AuraAppModel?, actions: AuraAppActions, modifier: Modifier = Modifier) {
    AuraTheme(model?.appearance ?: AuraAppearance()) {
        when {
            model == null -> AuraSplashScreen(modifier)
            !model.onboardingComplete -> AuraOnboardingFlow(model, actions, modifier)
            else -> AuraMainHost(model, actions, modifier)
        }
    }
}

// ───────────────────────── Onboarding ─────────────────────────

@Composable
private fun AuraOnboardingFlow(model: AuraAppModel, actions: AuraAppActions, modifier: Modifier) {
    var step by rememberSaveable { mutableStateOf(0) }
    BackHandler(enabled = step > 0) { step -= 1 }
    when (step) {
        0 -> AuraWelcomeScreen(
            onGetStarted = { step = 1 },
            onPrivacyPolicy = actions.onOpenPrivacyPolicy,
            onTerms = actions.onOpenTerms,
            modifier = modifier,
        )
        1 -> AuraPermissionSetupScreen(
            permissions = model.permissions,
            onRequest = actions.onRequestPermission,
            onContinue = { step = 2 },
            onSkip = { step = 2 },
            onBack = { step = 0 },
            modifier = modifier,
        )
        else -> AuraActivationModeScreen(
            selected = model.activationSelected,
            available = model.activationAvailable,
            onSelect = actions.onSelectActivation,
            onContinue = actions.onOnboardingFinished,
            onBack = { step = 1 },
            modifier = modifier,
        )
    }
}

// ───────────────────────── Main app ─────────────────────────

@Composable
private fun AuraMainHost(model: AuraAppModel, actions: AuraAppActions, modifier: Modifier) {
    val stack = remember { mutableStateListOf<AuraDestination?>(null) } // null = control centre
    val current = stack.last()
    fun go(d: AuraDestination) { if (stack.last() != d) stack.add(d) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    BackHandler(enabled = stack.size > 1) { back() }
    LaunchedEffect(current) { actions.onScreenShown(current) }

    val spec: FiniteAnimationSpec<Float> = if (Aura.appearance.reducedMotion) snap() else tween(180)
    Crossfade(targetState = current, animationSpec = spec) { d ->
        when (d) {
            null -> AuraControlCentreScreen(model.controlCentre, ::go, modifier)
            AuraDestination.VoiceActivation -> AuraVoiceActivationScreen(model.voice, actions.voice, ::back, modifier)
            AuraDestination.Appearance -> AuraAppearanceScreen(model.appearance, actions.onAppearanceChange, ::back, modifier)
            AuraDestination.Overlay -> AuraOverlayPermissionScreen(
                status = model.overlayPermission,
                onGrant = { actions.onRequestPermission(PermissionId.Overlay) },
                onBack = ::back,
                modifier = modifier,
                onLearnMore = actions.onLearnMoreOverlay,
            )
            AuraDestination.Accessibility -> AuraAccessibilityScreen(model.accessibility, actions.accessibility, ::back, modifier)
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
            AuraDestination.About -> AuraAboutScreen(model.about, actions.about, ::back, modifier)
            AuraDestination.LlmSettings -> AuraLlmSettingsScreen(::back, modifier)
            AuraDestination.ScreenReading -> AuraScreenReadingScreen(model.screenReading, actions.screenReading, ::back, modifier)
            AuraDestination.MemoryPersonalContext,
            AuraDestination.MemoryHistory,
            AuraDestination.MemorySaved,
            AuraDestination.MemoryPrivacy,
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

private fun AuraDestination.listMeta(): Triple<String, String?, AuraGlyph> = when (this) {
    AuraDestination.MemoryPersonalContext -> Triple("Personal Context", "Your preferences and goals", AuraGlyph.Access)
    AuraDestination.MemoryHistory -> Triple("Conversation History", "Keep recent chat history", AuraGlyph.History)
    AuraDestination.MemorySaved -> Triple("Saved Information", "Notes, facts and details", AuraGlyph.Doc)
    AuraDestination.MemoryPrivacy -> Triple("Privacy Controls", "Manage what Aura remembers", AuraGlyph.Lock)
    AuraDestination.AutomationTriggers -> Triple("Smart Triggers", "Time, location, device state", AuraGlyph.Bolt)
    AuraDestination.AutomationRoutines -> Triple("Custom Routines", "Multi-step actions", AuraGlyph.Wave)
    AuraDestination.AutomationIntegrations -> Triple("App Integrations", "Connect your favorite apps", AuraGlyph.Overlay)
    AuraDestination.AutomationHistory -> Triple("Automation History", "View recent activity", AuraGlyph.History)
    else -> Triple(name, null, AuraGlyph.Info)
}
